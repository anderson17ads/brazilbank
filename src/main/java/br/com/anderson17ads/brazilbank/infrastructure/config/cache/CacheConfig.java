package br.com.anderson17ads.brazilbank.infrastructure.config.cache;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedCustomer;
import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachingCustomerRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;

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

    /**
     * Each cache has its own time to live and is stored as JSON, readable with redis-cli. The default (Java
     * serialization) would require the domain classes to implement Serializable and would break at every change to them.
     *
     * <p>Transaction aware: a change is only written to (or removed from) the cache after the database commits, so a
     * rolled back change never reaches it.
     */
    @Bean
    public RedisCacheManagerBuilderCustomizer cacheCustomizer(
            ObjectMapper objectMapper,
            @Value("${cache.customers.time-to-live}") Duration customersTimeToLive
    ) {
        return builder -> builder
                .transactionAware()
                .withCacheConfiguration(CachingCustomerRepository.CACHE_NAME, jsonCache(
                        CachedCustomer.class, objectMapper, customersTimeToLive
                ));
    }

    private static <T> RedisCacheConfiguration jsonCache(Class<T> type, ObjectMapper objectMapper, Duration timeToLive) {
        Jackson2JsonRedisSerializer<T> serializer = new Jackson2JsonRedisSerializer<>(type);
        serializer.setObjectMapper(objectMapper);
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(timeToLive)
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));
    }
}
