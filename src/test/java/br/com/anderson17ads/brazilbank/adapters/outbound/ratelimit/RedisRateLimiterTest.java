package br.com.anderson17ads.brazilbank.adapters.outbound.ratelimit;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CacheCircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The decisions around the count. The count itself (the script in Redis) is tested against a real Redis, in
 * LoginRateLimitIntegrationTest.
 */
class RedisRateLimiterTest {

    private static final int MAX_REQUESTS = 3;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final CircuitBreaker circuitBreaker = CacheCircuitBreaker.create(Duration.ofSeconds(10));
    private final RedisRateLimiter limiter = new RedisRateLimiter(redis, circuitBreaker, "login", MAX_REQUESTS, WINDOW);

    @Test
    void shouldLetTheLastRequestOfTheLimitIn() {
        // given
        redisCounts(MAX_REQUESTS, 60_000);

        // when / then
        assertThat(limiter.tryAcquire("203.0.113.7")).isEmpty();
    }

    @Test
    void shouldRefuseTheRequestOverTheLimitUntilTheWindowEnds() {
        // given
        redisCounts(MAX_REQUESTS + 1, 60_000);

        // when / then
        assertThat(limiter.tryAcquire("203.0.113.7")).contains(Duration.ofMinutes(1));
    }

    @Test
    void shouldKeepOnlyAHashOfTheAddressInRedis() {
        // given
        redisCounts(1, 60_000);

        // when
        limiter.tryAcquire("203.0.113.7");

        // then
        ArgumentCaptor<List<String>> keys = ArgumentCaptor.captor();
        verify(redis).execute(any(RedisScript.class), keys.capture(), any());
        assertThat(keys.getValue()).singleElement(InstanceOfAssertFactories.STRING)
                .matches("rate-limit::login::[0-9a-f]{64}")
                .doesNotContain("203.0.113.7");
    }

    @Test
    void shouldLetTheRequestInWhenRedisFails() {
        // given
        when(redis.execute(any(RedisScript.class), anyList(), any())).thenThrow(new RedisConnectionFailureException("down"));

        // when / then
        assertThat(limiter.tryAcquire("203.0.113.7")).isEmpty();
    }

    @Test
    void shouldNotTryRedisWhileTheCircuitIsOpen() {
        // given
        circuitBreaker.transitionToOpenState();

        // when
        assertThat(limiter.tryAcquire("203.0.113.7")).isEmpty();

        // then
        verify(redis, never()).execute(any(RedisScript.class), anyList(), any());
    }

    private void redisCounts(long count, long millisLeft) {
        when(redis.execute(any(RedisScript.class), anyList(), any())).thenReturn(List.of(count, millisLeft));
    }
}
