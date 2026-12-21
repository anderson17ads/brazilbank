package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundCustomerMapper;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;

import java.util.Optional;
import java.util.UUID;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Keeps the customers read by id in a cache, in front of the real repository (a decorator: same interface, it only
 * adds the cache). Neither the use cases nor the domain know about it: they still talk to a CustomerRepository.
 *
 * <p>Only what is read by id is cached. Existence checks and locks always go to the database: they guard
 * constraints, and a stale answer there would let a rule be broken.
 *
 * <p>The cache only makes reads faster; it is never needed. If it fails (e.g. Redis is down), the customer is read
 * from the database as if it were not cached. After a few failures a circuit breaker stops trying it for a while
 * ({@link CacheCircuitBreaker}), so a Redis that does not answer costs its timeout only a few times, not at every read.
 */
public class CachingCustomerRepository implements CustomerRepository {
    public static final String CACHE_NAME = "customers";

    private static final Logger log = LoggerFactory.getLogger(CachingCustomerRepository.class);

    private final CustomerRepository database;
    private final Cache cache;
    private final CircuitBreaker circuitBreaker;

    public CachingCustomerRepository(CustomerRepository database, Cache cache, CircuitBreaker circuitBreaker) {
        this.database = database;
        this.cache = cache;
        this.circuitBreaker = circuitBreaker;
    }

    /**
     * Removes the saved customer from the cache, so the next read gets the new version from the database.
     * The removal waits for the commit (the cache is transaction aware): before it, the database still has the old one.
     * It is tried even with the circuit open: skipping it would leave the old version in Redis for when it comes back,
     * and saving is rare enough to afford the wait.
     */
    @Override
    public Customer save(Customer customer) {
        Customer saved = database.save(customer);
        evict(saved.getId());
        return saved;
    }

    @Override
    public Optional<Customer> findById(UUID id) {
        Optional<Customer> cached = readFromCache(id);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<Customer> customer = database.findById(id);
        customer.ifPresent(this::writeToCache);
        return customer;
    }

    private Optional<Customer> readFromCache(UUID id) {
        try {
            CachedCustomer cached = circuitBreaker.executeSupplier(() -> cache.get(key(id), CachedCustomer.class));
            return Optional.ofNullable(cached).map(OutboundCustomerMapper::toDomain);
        } catch (CallNotPermittedException e) {
            // The circuit is open: Redis is known to be failing, so it is not even tried
            return Optional.empty();
        } catch (RuntimeException e) {
            warnCacheFailure("read", e);
            return Optional.empty();
        }
    }

    private void writeToCache(Customer customer) {
        try {
            circuitBreaker.executeRunnable(() -> cache.put(key(customer.getId()), CachedCustomer.from(customer)));
        } catch (CallNotPermittedException e) {
            // The circuit is open: the customer is simply not cached this time
        } catch (RuntimeException e) {
            warnCacheFailure("write", e);
        }
    }

    private void evict(UUID id) {
        try {
            cache.evict(key(id));
        } catch (RuntimeException e) {
            warnCacheFailure("evict", e);
        }
    }

    private static String key(UUID id) {
        return id.toString();
    }

    /**
     * Only the type of the error: the message of a serialization error could carry the cached data (CPF, e-mail).
     */
    private static void warnCacheFailure(String operation, RuntimeException e) {
        log.warn("Cache unavailable, using the database", kv("cache", CACHE_NAME), kv("operation", operation),
                kv("error", e.getClass().getSimpleName()));
    }

    @Override
    public Optional<Customer> findByEmail(Email email) {
        return database.findByEmail(email);
    }

    @Override
    public boolean existsById(UUID id) {
        return database.existsById(id);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return database.existsByEmail(email);
    }

    @Override
    public boolean existsByDocument(Document document) {
        return database.existsByDocument(document);
    }

    @Override
    public void lockById(UUID id) {
        database.lockById(id);
    }
}
