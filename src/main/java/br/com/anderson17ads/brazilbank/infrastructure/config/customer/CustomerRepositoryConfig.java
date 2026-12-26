package br.com.anderson17ads.brazilbank.infrastructure.config.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachingCustomerRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer.JpaCustomerRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer.JpaCustomerRepositoryAdapter;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class CustomerRepositoryConfig {
    /**
     * The database repository wrapped by the cache: whoever asks for a CustomerRepository gets both, and does not know it.
     */
    @Bean
    public CustomerRepository customerRepository(
            JpaCustomerRepository jpaCustomerRepository,
            CacheManager cacheManager,
            CircuitBreaker cacheCircuitBreaker,
            @Value("${cache.customers.time-to-live}") Duration timeToLive
    ) {
        return new CachingCustomerRepository(
                new JpaCustomerRepositoryAdapter(jpaCustomerRepository),
                cacheManager.getCache(CachingCustomerRepository.CACHE_NAME),
                cacheCircuitBreaker,
                timeToLive
        );
    }
}
