package br.com.anderson17ads.brazilbank.adapters.outbound.ratelimit;

import br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit.RateLimiter;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Counts in Redis, so every instance of the API sees the same count: counted in memory, each instance would allow
 * the whole limit, and more instances would mean more attempts.
 * <p>
 * A fixed window: the first request of a key starts it, and the count is gone when it ends. Simple and cheap (one
 * key per address), but an address can do up to twice the limit around the end of a window (the end of one and the
 * start of the next). For a limit against guessing passwords, that is enough.
 * <p>
 * Redis is not required: when it fails (or the circuit breaker is skipping it), the request goes on. Refusing every
 * login because the cache server is down would be worse than a few minutes without this limit, and the lock per
 * e-mail, in the database, keeps working.
 */
public class RedisRateLimiter implements RateLimiter {
    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    /**
     * Counting and starting the window in one step: with two commands, a failure between them would leave a key
     * without an expiration, and the address would be refused forever. Redis runs a script as a whole.
     */
    private static final RedisScript<List> COUNT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return {count, redis.call('PTTL', KEYS[1])}
            """, List.class);

    private final StringRedisTemplate redis;
    private final CircuitBreaker circuitBreaker;
    private final String name;
    private final int maxRequests;
    private final Duration window;

    /**
     * @param name part of the Redis key, to keep apart the counts of different limits
     */
    public RedisRateLimiter(
            StringRedisTemplate redis, CircuitBreaker circuitBreaker, String name, int maxRequests, Duration window
    ) {
        this.redis = redis;
        this.circuitBreaker = circuitBreaker;
        this.name = name;
        this.maxRequests = maxRequests;
        this.window = window;
    }

    @Override
    public Optional<Duration> tryAcquire(String key) {
        List<?> result;
        try {
            result = circuitBreaker.executeSupplier(() -> redis.execute(
                    COUNT, List.of(redisKey(key)), String.valueOf(window.toMillis())
            ));
        } catch (CallNotPermittedException e) {
            // Redis is being skipped: the circuit breaker already said so once, when it opened
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("Rate limit unavailable, letting the request in", kv("limit", name),
                    kv("error", e.getClass().getSimpleName()));
            return Optional.empty();
        }

        long count = ((Number) result.get(0)).longValue();
        if (count <= maxRequests) {
            return Optional.empty();
        }
        long millisLeft = ((Number) result.get(1)).longValue();
        return Optional.of(millisLeft > 0 ? Duration.ofMillis(millisLeft) : window);
    }

    /**
     * The address is personal data: Redis keeps only its hash, as login_attempts does with the e-mail.
     */
    private String redisKey(String key) {
        return "rate-limit::" + name + "::" + sha256(key);
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }
}
