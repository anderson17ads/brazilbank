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
import org.springframework.data.redis.serializer.SerializationException;

import java.time.Duration;
import java.time.Instant;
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
 *
 * <p>A read that started before a change must not put the old version back in the cache after it. Two rules close
 * that race (the classic race of cache-aside):
 * <pre>
 *   reader: miss ── reads v1 ───────────────────────────── putIfAbsent(v1): v2 is there, ignored
 *   writer:                  saves v2 ── commit ── put(v2)
 * </pre>
 * Saving writes the new version, instead of only removing the old one (a removal would leave the key empty for the
 * late reader to fill with v1). And a read writes with putIfAbsent (SET NX in Redis): it only fills an empty key,
 * never replaces what is there. What remains is the time to live: two changes of the same customer at the same
 * moment, or a write lost while Redis is unreachable, leave a stale copy for at most that long.
 *
 * <p>Redis sees the customer only encrypted ({@link CacheCipher}). An entry that cannot be decrypted (another key,
 * changed in Redis), or that is not of this customer or is past its own end of life, is a miss: removed, and read again
 * from the database. Whoever has the password of Redis can then only erase entries, which costs a query.
 */
public class CachingCustomerRepository implements CustomerRepository {
    public static final String CACHE_NAME = "customers";

    private static final Logger log = LoggerFactory.getLogger(CachingCustomerRepository.class);

    private final CustomerRepository database;
    private final Cache cache;
    private final CircuitBreaker circuitBreaker;
    private final Duration timeToLive;

    /**
     * @param timeToLive the time to live of the cache, also written inside each entry
     */
    public CachingCustomerRepository(
            CustomerRepository database, Cache cache, CircuitBreaker circuitBreaker, Duration timeToLive
    ) {
        this.database = database;
        this.cache = cache;
        this.circuitBreaker = circuitBreaker;
        this.timeToLive = timeToLive;
    }

    /**
     * Writes the saved customer to the cache, replacing the old version. The write waits for the commit (the cache is
     * transaction aware): before it, the database still has the old version, and a rollback must not reach the cache.
     * It is sent even with the circuit open, because skipping it would leave the old version in Redis for when it
     * comes back. It never holds the request: since Spring Data Redis 4, put is sent without waiting for the answer.
     */
    @Override
    public Customer save(Customer customer) {
        Customer saved = database.save(customer);
        replaceInCache(saved);
        return saved;
    }

    @Override
    public Optional<Customer> findById(UUID id) {
        Optional<Customer> cached = readFromCache(id);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<Customer> customer = database.findById(id);
        customer.ifPresent(this::cacheIfAbsent);
        return customer;
    }

    private Optional<Customer> readFromCache(UUID id) {
        try {
            CachedCustomer cached = circuitBreaker.executeSupplier(() -> cache.get(key(id), CachedCustomer.class));
            if (cached == null) {
                return Optional.empty();
            }
            if (!cached.answersFor(id, Instant.now())) {
                // Not written by the API for this key: put there from another key, or kept past its end
                log.warn("Cache entry refused", kv("cache", CACHE_NAME), kv("reason", "wrong key or expired"));
                evictQuietly(id);
                return Optional.empty();
            }
            return Optional.of(OutboundCustomerMapper.toDomain(cached));
        } catch (CallNotPermittedException e) {
            // The circuit is open: Redis is known to be failing, so it is not even tried
            return Optional.empty();
        } catch (SerializationException e) {
            // Redis answered, but with something the key cannot decrypt (another key, or changed in Redis): removed,
            // so the next read fills it again
            warnCacheFailure("read", e);
            evictQuietly(id);
            return Optional.empty();
        } catch (RuntimeException e) {
            warnCacheFailure("read", e);
            return Optional.empty();
        }
    }

    /**
     * Only fills an empty key: if a change wrote a newer version meanwhile, the version this read got is older.
     * Unlike put, putIfAbsent waits for Redis's answer, so it goes through the circuit breaker like the reads.
     */
    private void cacheIfAbsent(Customer customer) {
        try {
            CachedCustomer cached = CachedCustomer.from(customer, validUntil());
            circuitBreaker.executeRunnable(() -> cache.putIfAbsent(key(customer.getId()), cached));
        } catch (CallNotPermittedException e) {
            // The circuit is open: the customer is simply not cached this time
        } catch (RuntimeException e) {
            warnCacheFailure("write", e);
        }
    }

    private void replaceInCache(Customer customer) {
        try {
            cache.put(key(customer.getId()), CachedCustomer.from(customer, validUntil()));
        } catch (RuntimeException e) {
            warnCacheFailure("replace", e);
        }
    }

    private Instant validUntil() {
        return Instant.now().plus(timeToLive);
    }

    private void evictQuietly(UUID id) {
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
