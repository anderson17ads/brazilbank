package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.data.redis.serializer.SerializationException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Keeps in a cache whether each session was ended, in front of the real repository (a decorator, as
 * {@link CachingCustomerRepository}). Every request with an access token asks it, so the answer must not cost a query
 * to the database each time. The use cases do not know about it.
 *
 * <p>The database is the truth: what is not in the cache (never read, expired, evicted when Redis was full, lost when
 * Redis restarted) is read from it. With Redis down, every request asks the database. A wrong answer can only come
 * from the cache itself, and the same two rules of the customer cache close that:
 * <pre>
 *   request: miss ── reads "active" ──────────────────────────── putIfAbsent(active): "ended" is there, ignored
 *   logout:                         ends the session ── commit ── put(ended)
 * </pre>
 * Ending a session writes "ended" (after the commit: the cache is transaction aware), replacing "active"; a read only
 * fills an empty key. What remains is a write lost while Redis was unreachable, which leaves "active" in the cache for
 * at most its short time to live.
 *
 * <p>Redis sees the answer only encrypted ({@link CacheCipher}), with the session and its own end of life inside
 * ({@link CachedSessionRevocation}). Whoever has the password of Redis cannot write "active" for an ended session: not
 * a new one (without the key), not another session's, not an old one of this session put back after the logout. An
 * entry like that is a miss, removed and read again from the database.
 *
 * <p>Only this answer is cached. Everything else (the tokens, the locks) always goes to the database.
 */
public class CachingRefreshTokenRepository implements RefreshTokenRepository {
    public static final String CACHE_NAME = "session-revocations";

    private static final Logger log = LoggerFactory.getLogger(CachingRefreshTokenRepository.class);

    private final RefreshTokenRepository database;
    private final Cache cache;
    private final CircuitBreaker circuitBreaker;
    private final Duration timeToLive;

    /**
     * @param timeToLive the time to live of the cache, also written inside each entry
     */
    public CachingRefreshTokenRepository(
            RefreshTokenRepository database, Cache cache, CircuitBreaker circuitBreaker, Duration timeToLive
    ) {
        this.database = database;
        this.cache = cache;
        this.circuitBreaker = circuitBreaker;
        this.timeToLive = timeToLive;
    }

    @Override
    public boolean isSessionRevoked(UUID familyId) {
        Optional<Boolean> cached = readFromCache(familyId);
        if (cached.isPresent()) {
            return cached.get();
        }
        boolean revoked = database.isSessionRevoked(familyId);
        cacheIfAbsent(familyId, revoked);
        return revoked;
    }

    /**
     * Writes "ended" after the commit, as {@link CachingCustomerRepository#save} does: before it, the session is still
     * active in the database, and a rollback must not reach the cache. Sent even with the circuit open: skipped, it
     * would leave "active" in Redis for when it comes back.
     */
    @Override
    public void revokeFamily(UUID familyId, LocalDateTime now) {
        database.revokeFamily(familyId, now);
        markEnded(familyId);
    }

    @Override
    public Set<UUID> revokeAllOfCustomer(UUID customerId, LocalDateTime now) {
        Set<UUID> ended = database.revokeAllOfCustomer(customerId, now);
        ended.forEach(this::markEnded);
        return ended;
    }

    private Optional<Boolean> readFromCache(UUID familyId) {
        try {
            CachedSessionRevocation cached = circuitBreaker.executeSupplier(
                    () -> cache.get(key(familyId), CachedSessionRevocation.class)
            );
            if (cached == null) {
                return Optional.empty();
            }
            if (!cached.answersFor(familyId, Instant.now())) {
                // Not written by the API for this key: put there from another key, or put back past its end
                log.warn("Cache entry refused", kv("cache", CACHE_NAME), kv("reason", "wrong key or expired"));
                evictQuietly(familyId);
                return Optional.empty();
            }
            return Optional.of(cached.revoked());
        } catch (CallNotPermittedException e) {
            // The circuit is open: Redis is known to be failing, so it is not even tried
            return Optional.empty();
        } catch (SerializationException e) {
            // Redis answered, but with something the key cannot decrypt (another key, or changed in Redis): removed,
            // so the next read fills it again
            warnCacheFailure("read", e);
            evictQuietly(familyId);
            return Optional.empty();
        } catch (RuntimeException e) {
            warnCacheFailure("read", e);
            return Optional.empty();
        }
    }

    private void cacheIfAbsent(UUID familyId, boolean revoked) {
        try {
            CachedSessionRevocation answer = answer(familyId, revoked);
            circuitBreaker.executeRunnable(() -> cache.putIfAbsent(key(familyId), answer));
        } catch (CallNotPermittedException e) {
            // The circuit is open: the answer is simply not cached this time
        } catch (RuntimeException e) {
            warnCacheFailure("write", e);
        }
    }

    private void markEnded(UUID familyId) {
        try {
            cache.put(key(familyId), answer(familyId, true));
        } catch (RuntimeException e) {
            warnCacheFailure("replace", e);
        }
    }

    private CachedSessionRevocation answer(UUID familyId, boolean revoked) {
        return new CachedSessionRevocation(familyId, revoked, Instant.now().plus(timeToLive));
    }

    private void evictQuietly(UUID familyId) {
        try {
            cache.evict(key(familyId));
        } catch (RuntimeException e) {
            warnCacheFailure("evict", e);
        }
    }

    private static String key(UUID familyId) {
        return familyId.toString();
    }

    private static void warnCacheFailure(String operation, RuntimeException e) {
        log.warn("Cache unavailable, using the database", kv("cache", CACHE_NAME), kv("operation", operation),
                kv("error", e.getClass().getSimpleName()));
    }

    @Override
    public void save(RefreshToken token) {
        database.save(token);
    }

    @Override
    public Optional<UUID> findCustomerIdByTokenHash(String tokenHash) {
        return database.findCustomerIdByTokenHash(tokenHash);
    }

    @Override
    public Optional<RefreshToken> lockByTokenHash(String tokenHash) {
        return database.lockByTokenHash(tokenHash);
    }

    @Override
    public PageResult<ActiveSession> findActiveSessionsOf(UUID customerId, LocalDateTime now, int page, int size) {
        return database.findActiveSessionsOf(customerId, now, page, size);
    }

    @Override
    public boolean isActiveSessionOf(UUID customerId, UUID familyId, LocalDateTime now) {
        return database.isActiveSessionOf(customerId, familyId, now);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int limit) {
        return database.deleteExpired(now, limit);
    }
}
