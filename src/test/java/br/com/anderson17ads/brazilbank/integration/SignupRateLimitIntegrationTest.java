package br.com.anderson17ads.brazilbank.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The limit of signups per client address, counted in a real Redis like the limit of logins.
 */
class SignupRateLimitIntegrationTest extends IntegrationTest {

    @Value("${rate-limit.signup.max-requests}")
    private int maxRequests;

    @Value("${rate-limit.signup.window}")
    private Duration window;

    @Autowired
    private RestTestClient http;

    @Test
    void shouldRefuseAnAddressThatSignsUpTooMuch() {
        // given: the limit used up, by one signup and its repetitions (refused, but counted: the limit comes first)
        assertThat(signUp().getStatus()).isEqualTo(HttpStatus.CREATED);
        for (int i = 1; i < maxRequests; i++) {
            assertThat(signUp().getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        // when
        EntityExchangeResult<String> response = signUp();

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getResponseBody()).contains("Too many requests from this address");
        long retryAfter = Long.parseLong(response.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter).isBetween(1L, window.toSeconds());
        assertThat(count("customers")).isEqualTo(1);
    }

    @Test
    void shouldNotLimitTheCustomerReadingTheirOwnData() {
        // given the signups of this address used up
        UUID customerId = givenCustomer();
        for (int i = 0; i < maxRequests; i++) {
            signUp();
        }

        // when / then: only POST /customers is limited, not the routes below it
        assertThat(loggedInAs(customerId).get().uri("/customers/" + customerId).exchange().returnResult(String.class)
                .getStatus()).isEqualTo(HttpStatus.OK);
    }

    private EntityExchangeResult<String> signUp() {
        Map<String, Object> customer = Map.of(
                "name", "Joao Pereira", "email", "joao.pereira@example.com", "document", "11144477735",
                "phone", "11912345678", "birth_date", "1985-03-20", "password", PASSWORD);
        return http.post().uri("/customers").body(customer).exchange().returnResult(String.class);
    }
}
