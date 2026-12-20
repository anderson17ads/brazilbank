package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CachingCustomerRepositoryTest {

    private static final UUID ID = UUID.randomUUID();

    private CustomerRepository database;
    private Cache cache;
    private CachingCustomerRepository repository;

    @BeforeEach
    void setUp() {
        database = mock(CustomerRepository.class);
        // Spring's in-memory cache: the same interface as the Redis one
        cache = new ConcurrentMapCache(CachingCustomerRepository.CACHE_NAME, false);
        repository = new CachingCustomerRepository(database, cache);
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
    void shouldRemoveTheCustomerFromTheCacheWhenItIsSaved() {
        // given
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        when(database.save(any(Customer.class))).thenReturn(customer());
        repository.findById(ID);

        // when
        repository.save(customer());
        repository.findById(ID);

        // then: the read after the save goes to the database again
        verify(database, times(2)).findById(ID);
    }

    @Test
    void shouldReadFromTheDatabaseWhenTheCacheFails() {
        // given
        Cache broken = mock(Cache.class);
        when(broken.get(any(), eq(CachedCustomer.class))).thenThrow(new IllegalStateException("Redis is down"));
        doThrow(new IllegalStateException("Redis is down")).when(broken).put(any(), any());
        when(database.findById(ID)).thenReturn(Optional.of(customer()));
        CachingCustomerRepository withBrokenCache = new CachingCustomerRepository(database, broken);

        // when
        Optional<Customer> customer = withBrokenCache.findById(ID);

        // then
        assertSameCustomer(customer.get(), customer());
    }

    @Test
    void shouldSaveWhenTheCacheFailsToRemoveTheCustomer() {
        // given
        Cache broken = mock(Cache.class);
        doThrow(new IllegalStateException("Redis is down")).when(broken).evict(any());
        when(database.save(any(Customer.class))).thenReturn(customer());

        // when
        Customer saved = new CachingCustomerRepository(database, broken).save(customer());

        // then
        assertThat(saved.getId()).isEqualTo(ID);
    }

    @Test
    void shouldAlwaysAskTheDatabaseWhetherACustomerExists() {
        // given: existence checks guard constraints, a stale answer would break them
        Cache spy = mock(Cache.class);
        when(database.existsById(ID)).thenReturn(true);

        // when
        boolean exists = new CachingCustomerRepository(database, spy).existsById(ID);

        // then
        assertThat(exists).isTrue();
        verifyNoInteractions(spy);
    }

    private static Customer customer() {
        return new Customer(
                ID, "Maria Silva", Email.of("maria.silva@example.com"), Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.of(2026, 1, 2, 3, 4, 5), LocalDateTime.of(2026, 2, 3, 4, 5, 6),
                null
        );
    }

    private static void assertSameCustomer(Customer actual, Customer expected) {
        assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }
}
