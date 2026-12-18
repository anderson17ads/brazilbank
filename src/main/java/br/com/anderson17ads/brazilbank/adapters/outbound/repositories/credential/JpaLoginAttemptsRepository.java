package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaLoginAttemptsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

import javax.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;

public interface JpaLoginAttemptsRepository extends JpaRepository<JpaLoginAttemptsEntity, String> {
    /**
     * Creates the row when missing. Two first logins at the same moment would both try to insert:
     * "ON CONFLICT DO NOTHING" lets the second one go on, instead of failing on the primary key.
     */
    @Modifying
    @Query(
            value = "INSERT INTO login_attempts (email_hash, failed_count) VALUES (:emailHash, 0) "
                    + "ON CONFLICT (email_hash) DO NOTHING",
            nativeQuery = true
    )
    void insertIfAbsent(@Param("emailHash") String emailHash);

    /**
     * Same rule as LoginAttempts.isInactiveAt. "SKIP LOCKED" leaves alone the rows a login is using right now.
     */
    @Modifying
    @Transactional
    @Query(
            value = "DELETE FROM login_attempts WHERE email_hash IN (SELECT email_hash FROM login_attempts "
                    + "WHERE (locked_until IS NULL OR locked_until <= :now) "
                    + "AND (first_failure_at IS NULL OR first_failure_at <= :failuresStartedBefore) "
                    + "LIMIT :limit FOR UPDATE SKIP LOCKED)",
            nativeQuery = true
    )
    int deleteInactive(
            @Param("now") LocalDateTime now,
            @Param("failuresStartedBefore") LocalDateTime failuresStartedBefore,
            @Param("limit") int limit
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM JpaLoginAttemptsEntity a WHERE a.emailHash = :emailHash")
    Optional<JpaLoginAttemptsEntity> findWithLockByEmailHash(@Param("emailHash") String emailHash);
}
