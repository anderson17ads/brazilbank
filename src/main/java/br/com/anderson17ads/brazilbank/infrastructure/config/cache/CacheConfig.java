package br.com.anderson17ads.brazilbank.infrastructure.config.cache;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CacheCircuitBreaker;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedCustomer;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CacheCipher;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedSessionRevocation;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachingCustomerRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.EncryptedRedisSerializer;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachingRefreshTokenRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.Base64;

/**
 * Caches in Redis. The code uses Spring's Cache interface, not Redis directly: an in-memory cache (in the unit tests)
 * or another server would be a change here only.
 *
 * <p>{@code @EnableCaching} is what makes Spring Boot create the CacheManager and its metrics (cache_gets_total, with
 * hits and misses). The code does not use {@code @Cacheable}: the cache is a decorator of the repository, where its
 * failures are handled.
 */
@Configuration
@EnableCaching
public class CacheConfig {
    private static final int ENCRYPTION_KEY_BYTES = 32;

    /**
     * Each cache has its own time to live and is stored as JSON, encrypted ({@link CacheCipher}). JSON, not the default
     * (Java serialization), which would require the domain classes to implement Serializable and would break at every
     * change to them.
     *
     * <p>Transaction aware: a change is only written to (or removed from) the cache after the database commits, so a
     * rolled back change never reaches it.
     */
    @Bean
    public RedisCacheManagerBuilderCustomizer cacheCustomizer(
            ObjectMapper objectMapper,
            @Value("${cache.customers.time-to-live}") Duration customersTimeToLive,
            @Value("${cache.session-revocations.time-to-live}") Duration sessionRevocationsTimeToLive,
            @Value("${cache.encryption-key:}") String encryptionKey,
            @Value("${spring.data.redis.password:}") String redisPassword,
            @Value("${spring.data.redis.ssl.enabled:false}") boolean redisTls
    ) {
        requirePassword(redisPassword);
        requireTls(redisTls);
        CacheCipher cipher = new CacheCipher(encryptionKey(encryptionKey));
        return builder -> builder
                .transactionAware()
                .withCacheConfiguration(CachingCustomerRepository.CACHE_NAME, jsonCache(
                        CachedCustomer.class, objectMapper, cipher, customersTimeToLive
                ))
                .withCacheConfiguration(CachingRefreshTokenRepository.CACHE_NAME, jsonCache(
                        CachedSessionRevocation.class, objectMapper, cipher, sessionRevocationsTimeToLive
                ));
    }

    /**
     * Redis holds personal data (the e-mail and CPF of the cached customers). Without a password, anyone who reaches
     * its port reads them. There is no default value on purpose, as with JWT_SECRET: it would be public in the
     * repository. A missing password is a deploy mistake, so the application refuses to start instead of running
     * without the cache (every command would be refused, and the cache would be off in silence).
     */
    static void requirePassword(String redisPassword) {
        if (redisPassword.isBlank()) {
            throw new IllegalStateException("Set REDIS_PASSWORD (environment or .env file). See README.");
        }
    }

    /**
     * Without TLS, the password and the cached e-mails and CPFs cross the network in plain text, readable by anyone who
     * sees the traffic. Redis only accepts TLS (redis/redis.conf), so turning it off here would not reach Redis
     * anyway: the cache would be off in silence, every read going to the database.
     */
    static void requireTls(boolean redisTls) {
        if (!redisTls) {
            throw new IllegalStateException("Redis is only reached through TLS: set spring.data.redis.ssl.enabled=true "
                    + "and the authority of its certificate (REDIS_CA_CERT). See README.");
        }
    }

    /**
     * The key that encrypts what goes to Redis: whoever reads Redis (with its password, or a copy of its memory) does
     * not read the e-mails and CPFs without it. It never goes to Redis, and has no default value, as REDIS_PASSWORD.
     * 32 random bytes (AES-256) in Base64. Changing it only empties the cache (see CacheCipher).
     */
    static SecretKey encryptionKey(String base64) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException notBase64) {
            key = new byte[0];
        }
        if (key.length != ENCRYPTION_KEY_BYTES) {
            throw new IllegalStateException(String.format("Set CACHE_ENCRYPTION_KEY (environment or .env file) with "
                    + "%d random bytes in Base64: openssl rand -base64 %d. See README.",
                    ENCRYPTION_KEY_BYTES, ENCRYPTION_KEY_BYTES));
        }
        return new SecretKeySpec(key, "AES");
    }

    @Bean
    public CircuitBreaker cacheCircuitBreaker(@Value("${cache.circuit-breaker.open-for}") Duration openFor) {
        return CacheCircuitBreaker.create(openFor);
    }

    /**
     * 1 while the circuit is open or trying Redis again, 0 when the cache works. A MeterBinder, like the other metrics:
     * the circuit breaker does not depend on the metrics registry, and is the same with or without it.
     */
    @Bean
    public MeterBinder cacheCircuitBreakerMetrics(CircuitBreaker cacheCircuitBreaker) {
        return registry -> Gauge.builder("brazilbank.cache.circuit.open", cacheCircuitBreaker,
                        circuitBreaker -> circuitBreaker.getState() == CircuitBreaker.State.CLOSED ? 0 : 1)
                .description("Whether the cache is being skipped because Redis keeps failing")
                .register(registry);
    }

    private static <T> RedisCacheConfiguration jsonCache(
            Class<T> type, ObjectMapper objectMapper, CacheCipher cipher, Duration timeToLive
    ) {
        EncryptedRedisSerializer<T> serializer = new EncryptedRedisSerializer<>(
                new JacksonJsonRedisSerializer<>(objectMapper, type), cipher
        );
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(timeToLive)
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));
    }
}
