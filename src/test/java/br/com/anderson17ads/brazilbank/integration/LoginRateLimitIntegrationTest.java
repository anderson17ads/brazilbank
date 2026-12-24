package br.com.anderson17ads.brazilbank.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The limit per client address, counted in a real Redis. Every request of a test comes from the same address
 * (the test itself), as an attacker trying many e-mails would.
 */
class LoginRateLimitIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";

    @Value("${rate-limit.login.max-requests}")
    private int maxRequests;

    @Value("${rate-limit.login.window}")
    private Duration window;

    @Autowired
    private RestTestClient http;

    @Autowired
    private StringRedisTemplate redis;

    @Test
    void shouldRefuseAnAddressThatTriesTooManyEmails() {
        // given: a few passwords on many e-mails, none of them locked (each one fails once)
        for (int i = 0; i < maxRequests; i++) {
            assertThat(login("someone-" + i + "@example.com", "wrong-password").getStatus())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        // when
        EntityExchangeResult<String> response = login("one-more@example.com", "wrong-password");

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getResponseBody()).contains("Too many requests from this address");
        long retryAfter = Long.parseLong(response.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter).isBetween(1L, window.toSeconds());
        // refused before the use case: the e-mail of the refused request was not counted as a failure
        assertThat(count("login_attempts")).isEqualTo(maxRequests);
    }

    @Test
    void shouldRefuseEvenTheRightPasswordWhileTheAddressIsOverTheLimit() {
        // given
        givenCustomer();
        for (int i = 0; i < maxRequests; i++) {
            login("someone-" + i + "@example.com", "wrong-password");
        }

        // when
        EntityExchangeResult<String> response = login(EMAIL, PASSWORD);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getResponseBody()).contains("Too many requests from this address");
    }

    @Test
    void shouldIgnoreTheAddressTheClientSaysItHas() {
        // given: every request says it comes from a different address
        for (int i = 0; i < maxRequests; i++) {
            loginSayingTheAddressIs("198.51.100." + i, "someone-" + i + "@example.com");
        }

        // when
        EntityExchangeResult<String> response = loginSayingTheAddressIs("198.51.100.250", "one-more@example.com");

        // then: counted by the address that connected, the same for all of them
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getResponseBody()).contains("Too many requests from this address");
    }

    @Test
    void shouldKeepOnlyAHashOfTheAddressForTheLengthOfTheWindow() {
        // when
        login("someone@example.com", "wrong-password");

        // then
        // KEYS as the test administrator: the API's user cannot list the keys
        Set<String> keys = RedisContainer.asAdmin().keys("rate-limit::login::*");
        assertThat(keys).singleElement().asString()
                .matches("rate-limit::login::[0-9a-f]{64}")
                .doesNotContain("127.0.0.1");
        assertThat(redis.opsForValue().get(keys.iterator().next())).isEqualTo("1");
        assertThat(redis.getExpire(keys.iterator().next(), TimeUnit.SECONDS)).isBetween(1L, window.toSeconds());
    }

    @Test
    void shouldLetTheLoginInWhenRedisStopsAnswering() {
        // given
        givenCustomer();
        String containerId = RedisContainer.getInstance().getContainerId();
        RedisContainer.getInstance().getDockerClient().pauseContainerCmd(containerId).exec();
        try {
            // when
            EntityExchangeResult<String> response = login(EMAIL, PASSWORD);

            // then: without the limit for a while, but logins keep working (the lock per e-mail is in the database)
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        } finally {
            RedisContainer.getInstance().getDockerClient().unpauseContainerCmd(containerId).exec();
        }
    }

    private EntityExchangeResult<String> login(String email, String password) {
        return http.post().uri("/auth/login").body(Map.of("email", email, "password", password))
                .exchange().returnResult(String.class);
    }

    private EntityExchangeResult<String> loginSayingTheAddressIs(String address, String email) {
        return http.post().uri("/auth/login").header("X-Forwarded-For", address)
                .body(Map.of("email", email, "password", "wrong-password"))
                .exchange().returnResult(String.class);
    }
}
