package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.data.redis.RedisConnectionFailureException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CachingRefreshTokenRepositoryTest {

    private static final UUID SESSION_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Duration TIME_TO_LIVE = Duration.ofMinutes(1);

    private RefreshTokenRepository database;
    private Cache cache;
    private CircuitBreaker circuitBreaker;
    private CachingRefreshTokenRepository repository;

    @BeforeEach
    void setUp() {
        database = mock(RefreshTokenRepository.class);
        // Spring's in-memory cache: the same interface as the Redis one
        cache = spy(new ConcurrentMapCache(CachingRefreshTokenRepository.CACHE_NAME, false));
        circuitBreaker = CacheCircuitBreaker.create(Duration.ofMinutes(1));
        repository = new CachingRefreshTokenRepository(database, cache, circuitBreaker, TIME_TO_LIVE);
    }

    @Test
    void shouldAskTheDatabaseOnlyOnceWhenTheSameSessionIsCheckedTwice() {
        // given
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(false);

        // when
        repository.isSessionRevoked(SESSION_ID);
        boolean second = repository.isSessionRevoked(SESSION_ID);

        // then: every request asks, but only the first one costs a query
        assertThat(second).isFalse();
        verify(database, times(1)).isSessionRevoked(SESSION_ID);
    }

    @Test
    void shouldAnswerEndedRightAfterTheSessionIsEndedThoughActiveWasCached() {
        // given: a request cached "active"
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(false);
        repository.isSessionRevoked(SESSION_ID);

        // when
        repository.revokeFamily(SESSION_ID, LocalDateTime.now());

        // then: not when the cached answer expires, but right away
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
        verify(database).revokeFamily(any(), any());
        verify(database, times(1)).isSessionRevoked(SESSION_ID);
    }

    @Test
    void shouldEndInTheCacheEverySessionThePasswordChangeEnded() {
        // given
        UUID otherSession = UUID.randomUUID();
        when(database.revokeAllOfCustomer(any(), any())).thenReturn(Set.of(SESSION_ID, otherSession));

        // when
        Set<UUID> ended = repository.revokeAllOfCustomer(CUSTOMER_ID, LocalDateTime.now());

        // then
        assertThat(ended).containsExactlyInAnyOrder(SESSION_ID, otherSession);
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
        assertThat(repository.isSessionRevoked(otherSession)).isTrue();
        verify(database, times(0)).isSessionRevoked(any());
    }

    @Test
    void shouldNotLetALateReadPutActiveBackOverAnEndedSession() {
        // given a request that read "active" from the database just before the logout committed
        when(database.isSessionRevoked(SESSION_ID)).thenAnswer(invocation -> {
            repository.revokeFamily(SESSION_ID, LocalDateTime.now());
            return false;
        });

        // when
        repository.isSessionRevoked(SESSION_ID);

        // then: its late answer only fills an empty key, and "ended" was already there
        assertThat(cache.get(SESSION_ID.toString(), CachedSessionRevocation.class).revoked()).isTrue();
    }

    @Test
    void shouldAskTheDatabaseWhenTheAnswerIsOfAnotherSession() {
        // given: someone with the password of Redis copied the "active" of another session into this ended one's key
        cache.put(SESSION_ID.toString(), new CachedSessionRevocation(UUID.randomUUID(), false,
                Instant.now().plus(TIME_TO_LIVE)));
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(true);

        // when / then
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
    }

    @Test
    void shouldAskTheDatabaseWhenAnOldActiveIsPutBackAfterTheLogout() {
        // given: the "active" this session had before its logout, put back by someone with the password of Redis
        cache.put(SESSION_ID.toString(), new CachedSessionRevocation(SESSION_ID, false, Instant.now().minusSeconds(1)));
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(true);

        // when / then: past its own end of life, it is not an answer
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
    }

    @Test
    void shouldAskTheDatabaseWhenTheCacheFails() {
        // given
        doThrow(new RedisConnectionFailureException("down")).when(cache).get(anyString(), any(Class.class));
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(true);

        // when / then: the database is the truth, so a Redis failure never lets an ended session in
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
    }

    @Test
    void shouldAskTheDatabaseWithoutTryingTheCacheWhileTheCircuitIsOpen() {
        // given
        circuitBreaker.transitionToOpenState();
        when(database.isSessionRevoked(SESSION_ID)).thenReturn(true);

        // when / then
        assertThat(repository.isSessionRevoked(SESSION_ID)).isTrue();
        verify(cache, times(0)).get(anyString(), any(Class.class));
    }

    @Test
    void shouldEndTheSessionInTheDatabaseEvenWhenTheCacheFails() {
        // given
        doThrow(new RedisConnectionFailureException("down")).when(cache).put(any(), any());

        // when
        repository.revokeFamily(SESSION_ID, LocalDateTime.now());

        // then: the database has it, and answers while the cache is out
        verify(database).revokeFamily(any(), any());
    }

    @Test
    void shouldNotUseTheCacheForTheTokensThemselves() {
        // when
        repository.findCustomerIdByTokenHash("hash");
        repository.lockByTokenHash("hash");
        repository.deleteExpired(LocalDateTime.now(), 10);

        // then
        verify(database).findCustomerIdByTokenHash("hash");
        verify(database).lockByTokenHash("hash");
        verifyNoInteractions(cache);
    }
}
