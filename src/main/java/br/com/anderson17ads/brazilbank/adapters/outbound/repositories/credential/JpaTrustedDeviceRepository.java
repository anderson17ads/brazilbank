package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTrustedDeviceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface JpaTrustedDeviceRepository extends JpaRepository<JpaTrustedDeviceEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM JpaTrustedDeviceEntity d WHERE d.tokenHash = :tokenHash")
    Optional<JpaTrustedDeviceEntity> findWithLockByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("DELETE FROM JpaTrustedDeviceEntity d WHERE d.customerId = :customerId")
    void deleteAllOfCustomer(@Param("customerId") UUID customerId);

    @Modifying
    @Transactional
    @NativeQuery("""
            DELETE FROM trusted_devices WHERE id IN (SELECT id FROM trusted_devices WHERE expires_at <= :now
            LIMIT :limit FOR UPDATE SKIP LOCKED)
            """)
    int deleteExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
