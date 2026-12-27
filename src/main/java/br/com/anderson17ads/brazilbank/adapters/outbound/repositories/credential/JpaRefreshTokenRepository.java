package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaRefreshTokenEntity;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaRefreshTokenRepository extends JpaRepository<JpaRefreshTokenEntity, UUID> {
    /**
     * Only the column, not the entity: an entity read here would stay in memory (the persistence context) and be
     * returned again, as it was, by the locking read that comes after.
     */
    @Query("SELECT t.customerId FROM JpaRefreshTokenEntity t WHERE t.tokenHash = :tokenHash")
    Optional<UUID> findCustomerIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM JpaRefreshTokenEntity t WHERE t.tokenHash = :tokenHash")
    Optional<JpaRefreshTokenEntity> findWithLockByTokenHash(@Param("tokenHash") String tokenHash);

    /**
     * In a session, only the newest token is neither used nor revoked (the others were exchanged for the next one):
     * one row per session, and its creation is the last time the session got tokens. The login is the oldest token of
     * the family, which the cleanup only deletes when the session ends (index refresh_tokens_open_sessions_idx, and
     * refresh_tokens_family_id_idx for the login).
     */
    @Query(value = """
            SELECT new br.com.anderson17ads.brazilbank.domain.credential.ActiveSession(
                t.familyId,
                (SELECT min(f.createdAt) FROM JpaRefreshTokenEntity f WHERE f.familyId = t.familyId),
                t.createdAt, t.expiresAt, t.device)
            FROM JpaRefreshTokenEntity t
            WHERE t.customerId = :customerId AND t.usedAt IS NULL AND t.revokedAt IS NULL AND t.expiresAt > :now
            ORDER BY t.createdAt DESC, t.familyId DESC
            """, countQuery = """
            SELECT count(t) FROM JpaRefreshTokenEntity t
            WHERE t.customerId = :customerId AND t.usedAt IS NULL AND t.revokedAt IS NULL AND t.expiresAt > :now
            """)
    Page<ActiveSession> findActiveSessions(
            @Param("customerId") UUID customerId, @Param("now") LocalDateTime now, Pageable pageable
    );

    boolean existsByCustomerIdAndFamilyIdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(
            UUID customerId, UUID familyId, LocalDateTime now
    );

    @Modifying
    @Query("UPDATE JpaRefreshTokenEntity t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL")
    void revokeFamily(@Param("familyId") UUID familyId, @Param("now") LocalDateTime now);

    @Query("SELECT DISTINCT t.familyId FROM JpaRefreshTokenEntity t WHERE t.customerId = :customerId AND t.revokedAt IS NULL")
    List<UUID> findUnrevokedFamilyIdsOfCustomer(@Param("customerId") UUID customerId);

    /**
     * Read in every request while Redis is down (index refresh_tokens_family_id_idx).
     */
    boolean existsByFamilyIdAndRevokedAtIsNotNull(UUID familyId);

    @Modifying
    @Query("UPDATE JpaRefreshTokenEntity t SET t.revokedAt = :now WHERE t.customerId = :customerId AND t.revokedAt IS NULL")
    void revokeAllOfCustomer(@Param("customerId") UUID customerId, @Param("now") LocalDateTime now);

    @Modifying
    @Transactional
    @NativeQuery("""
            DELETE FROM refresh_tokens WHERE id IN (SELECT id FROM refresh_tokens WHERE expires_at <= :now
            LIMIT :limit FOR UPDATE SKIP LOCKED)
            """)
    int deleteExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
