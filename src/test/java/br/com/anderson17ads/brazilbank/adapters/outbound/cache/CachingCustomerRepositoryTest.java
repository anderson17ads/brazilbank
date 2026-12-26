package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.data.redis.serializer.SerializationException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CachingCustomerRepositoryTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Duration TIME_TO_LIVE = Duration.ofMinutes(10);

    private CustomerRepository database;
    private Cache cache;
    private CircuitBreaker circuitBreaker;
    private CachingCustomerRepository repository;

    @BeforeEach
    void setUp() {
        database = mock(CustomerRepository.class);
        // Spring's in-memory cache: the same interface as the Redis one
        cache = new ConcurrentMapCache(CachingCustomerRepository.CACHE_NAME, false);
        circuitBreaker = CacheCircuitBreaker.create(Duration.ofMinutes(1));
        repository = new CachingCustomerRepository(database, cache, circuitBreaker, TIME_TO_LIVE);
    }

    @Test
    void shouldReadFromTheDatabaseOnlyOnceWhenTheCustomerIsReadTwice() {
        // given
        when(database.findById(ID)).thenReturn(Optional.of(customer()));

        // when
        repository.findById(ID);
        Optional<Customer> second = repository.findById(ID);

        // then
        verify(database, times(1)).findById(ID);
        assertSameCustomer(second.get(), customer());
    }

    @Test
    void shouldNotCacheACustomerThatDoesNotExistWhenItIsRead() {
        // given: it may be created a moment later
        when(database.findById(ID)).thenReturn(Optional.empty());

        // when
        repository.findById(ID);
        Optional<Customer> second = repository.findById(ID);

        // then
        verify(database, times(2)).findById(ID);
        assertThat(second).isEmpty();
    }

    @Test
    void shouldReplaceTheCachedCustomerWhenItIsSaved() {
        // given a customer in the cache
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        when(database.save(any(Customer.class))).thenReturn(changedCustomer());
        repository.findById(ID);

        // when
        repository.save(changedCustomer());
        Optional<Customer> read = repository.findById(ID);

        // then: the new version, from the cache
        assertSameCustomer(read.get(), changedCustomer());
        verify(database, times(1)).findById(ID);
    }

    @Test
    void shouldKeepTheNewVersionWhenAReadThatStartedBeforeAChangeFinishesAfterIt() {
        // given a read that gets the old version from the database, while a change saves the new one
        when(database.save(any(Customer.class))).thenReturn(changedCustomer());
        when(database.findById(ID)).thenAnswer(invocation -> {
            repository.save(changedCustomer());
            return Optional.of(customer());
        });

        // when the late read finishes, and the customer is read again
        repository.findById(ID);
        Optional<Customer> next = repository.findById(ID);

        // then the late read did not put the old version back
        assertSameCustomer(next.get(), changedCustomer());
        verify(database, times(1)).findById(ID);
    }

    @Test
    void shouldReadFromTheDatabaseWhenTheCacheFails() {
        // given
        Cache broken = mock(Cache.class);
        when(broken.get(any(), eq(CachedCustomer.class))).thenThrow(new IllegalStateException("Redis is down"));
        when(broken.putIfAbsent(any(), any())).thenThrow(new IllegalStateException("Redis is down"));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        CachingCustomerRepository withBrokenCache = new CachingCustomerRepository(database, broken, circuitBreaker, TIME_TO_LIVE);

        // when
        Optional<Customer> customer = withBrokenCache.findById(ID);

        // then
        assertSameCustomer(customer.get(), customer());
    }

    @Test
    void shouldSaveWhenTheCacheFailsToReplaceTheCustomer() {
        // given
        Cache broken = mock(Cache.class);
        doThrow(new IllegalStateException("Redis is down")).when(broken).put(any(), any());
        when(database.save(any(Customer.class))).thenReturn(customer());

        // when
        Customer saved = new CachingCustomerRepository(database, broken, circuitBreaker, TIME_TO_LIVE).save(customer());

        // then
        assertThat(saved.getId()).isEqualTo(ID);
    }

    @Test
    void shouldStopTryingTheCacheWhenItKeepsFailing() {
        // given: a cache that fails, read until the circuit opens (each read tries to read and to write it)
        Cache broken = brokenCache(new IllegalStateException("Redis is down"));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        CachingCustomerRepository withBrokenCache = new CachingCustomerRepository(database, broken, circuitBreaker, TIME_TO_LIVE);
        for (int read = 0; read < 3; read++) {
            withBrokenCache.findById(ID);
        }
        clearInvocations(broken);

        // when
        Optional<Customer> customer = withBrokenCache.findById(ID);

        // then: straight to the database, without waiting for the cache
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertSameCustomer(customer.get(), customer());
        verifyNoInteractions(broken);
    }

    @Test
    void shouldUseTheCacheAgainWhenItWorksAfterTheCircuitOpened() {
        // given: an open circuit whose wait is over (the cache is tried once more)
        circuitBreaker.transitionToOpenState();
        circuitBreaker.transitionToHalfOpenState();
        when(database.findById(ID)).thenReturn(Optional.of(customer()));

        // when: the trial read misses and caches the customer, and the next read finds it
        repository.findById(ID);
        repository.findById(ID);

        // then
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        verify(database, times(1)).findById(ID);
    }

    @Test
    void shouldReadFromTheDatabaseWhenTheEntryIsOfAnotherCustomer() {
        // given: someone with the password of Redis copied another customer's (encrypted) entry into this key
        UUID otherId = UUID.randomUUID();
        cache.put(ID.toString(), new CachedCustomer(otherId, "João Pereira", "joao@example.com", "11144477735",
                "11900000000", LocalDate.of(1985, 3, 10), LocalDateTime.now(), null, null,
                Instant.now().plus(TIME_TO_LIVE)));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));

        // when
        Optional<Customer> found = repository.findById(ID);

        // then: never someone else's data; the entry is removed, and the right one takes its place
        assertSameCustomer(found.get(), customer());
        assertThat(cache.get(ID.toString(), CachedCustomer.class).id()).isEqualTo(ID);
    }

    @Test
    void shouldReadFromTheDatabaseWhenTheEntryIsPastItsOwnEnd() {
        // given: an old entry, put back by someone with the password of Redis (without a time to live)
        cache.put(ID.toString(), CachedCustomer.from(changedCustomer(), Instant.now().minusSeconds(1)));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));

        // when / then
        assertSameCustomer(repository.findById(ID).get(), customer());
    }

    @Test
    void shouldRemoveAnUnreadableEntry() {
        // given
        Cache withBadEntry = brokenCache(new SerializationException("Cannot be decrypted with this key"));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));

        // when
        new CachingCustomerRepository(database, withBadEntry, circuitBreaker, TIME_TO_LIVE).findById(ID);

        // then: otherwise the next reads could not fill the key (they only fill empty ones) until it expired
        verify(withBadEntry).evict(ID.toString());
    }

    @Test
    void shouldKeepTryingTheCacheWhenOnlyAValueIsUnreadable() {
        // given: one entry that cannot be read (e.g. written by an older version of the class); Redis itself works
        Cache withBadEntry = brokenCache(new SerializationException("Unreadable value"));
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        CachingCustomerRepository repositoryWithBadEntry =
                new CachingCustomerRepository(database, withBadEntry, circuitBreaker, TIME_TO_LIVE);

        // when
        for (int read = 0; read < 10; read++) {
            repositoryWithBadEntry.findById(ID);
        }

        // then: the cache stays on for the other customers
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void shouldAlwaysAskTheDatabaseWhetherACustomerExists() {
        // given: existence checks guard constraints, a stale answer would break them
        Cache spy = mock(Cache.class);
        when(database.existsById(ID)).thenReturn(true);

        // when
        boolean exists = new CachingCustomerRepository(database, spy, circuitBreaker, TIME_TO_LIVE).existsById(ID);

        // then
        assertThat(exists).isTrue();
        verifyNoInteractions(spy);
    }

    private static Cache brokenCache(RuntimeException failure) {
        Cache broken = mock(Cache.class);
        when(broken.get(any(), eq(CachedCustomer.class))).thenThrow(failure);
        when(broken.putIfAbsent(any(), any())).thenThrow(failure);
        return broken;
    }

    private static Customer customer() {
        return new Customer(
                ID, "Maria Silva", Email.of("maria.silva@example.com"), Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.of(2026, 1, 2, 3, 4, 5), LocalDateTime.of(2026, 2, 3, 4, 5, 6),
                null
        );
    }

    private static Customer changedCustomer() {
        return new Customer(
                ID, "Maria Souza", Email.of("maria.silva@example.com"), Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.of(2026, 1, 2, 3, 4, 5), LocalDateTime.of(2026, 3, 4, 5, 6, 7),
                null
        );
    }

    private static void assertSameCustomer(Customer actual, Customer expected) {
        assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }
}
