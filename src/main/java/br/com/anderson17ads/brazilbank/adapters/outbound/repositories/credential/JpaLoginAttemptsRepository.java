package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaLoginAttemptsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.LockModeType;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM JpaLoginAttemptsEntity a WHERE a.emailHash = :emailHash")
    Optional<JpaLoginAttemptsEntity> findWithLockByEmailHash(@Param("emailHash") String emailHash);
}
