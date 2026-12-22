package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimitInterceptorTest {

    private final List<String> countedKeys = new ArrayList<>();

    @Test
    void shouldLetTheRequestGoOnWhenTheAddressIsUnderTheLimit() {
        // given
        RateLimitInterceptor interceptor = new RateLimitInterceptor(limiterAnswering(Optional.empty()));

        // when
        boolean goesOn = interceptor.preHandle(requestFrom("203.0.113.7"), new MockHttpServletResponse(), new Object());

        // then
        assertThat(goesOn).isTrue();
        assertThat(countedKeys).containsExactly("203.0.113.7");
    }

    @Test
    void shouldRefuseTheRequestWhenTheAddressIsOverTheLimit() {
        // given
        RateLimitInterceptor interceptor = new RateLimitInterceptor(limiterAnswering(Optional.of(Duration.ofSeconds(42))));

        // when / then
        assertThatThrownBy(() -> interceptor.preHandle(requestFrom("203.0.113.7"), new MockHttpServletResponse(), new Object()))
                .isInstanceOfSatisfying(TooManyRequestsException.class,
                        e -> assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(42)));
    }

    @Test
    void shouldCountTheConnectedAddressNotTheOneTheClientWrites() {
        // given a client that says it is someone else
        RateLimitInterceptor interceptor = new RateLimitInterceptor(limiterAnswering(Optional.empty()));
        MockHttpServletRequest request = requestFrom("203.0.113.7");
        request.addHeader("X-Forwarded-For", "198.51.100.1");

        // when
        interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        // then
        assertThat(countedKeys).containsExactly("203.0.113.7");
    }

    private RateLimiter limiterAnswering(Optional<Duration> answer) {
        return key -> {
            countedKeys.add(key);
            return answer;
        };
    }

    private static MockHttpServletRequest requestFrom(String address) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        request.setRemoteAddr(address);
        return request;
    }
}
