package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaPasswordResetEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaPasswordResetRepository extends JpaRepository<JpaPasswordResetEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JpaPasswordResetEntity> findWithLockByCustomerId(UUID customerId);

    @Modifying
    @Transactional
    @NativeQuery("""
            DELETE FROM password_resets WHERE customer_id IN (SELECT customer_id FROM password_resets
            WHERE expires_at <= :now LIMIT :limit FOR UPDATE SKIP LOCKED)
            """)
    int deleteExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * Read by the partial index password_resets_due_idx.
     */
    @NativeQuery("""
            SELECT * FROM password_resets
            WHERE delivered_at IS NULL AND used_at IS NULL AND next_delivery_at <= :now AND created_at > :givenUpBefore
            ORDER BY next_delivery_at
            LIMIT :limit
            """)
    List<JpaPasswordResetEntity> findDue(
            @Param("now") LocalDateTime now, @Param("givenUpBefore") LocalDateTime givenUpBefore,
            @Param("limit") int limit
    );

    @NativeQuery("""
            SELECT min(created_at) FROM password_resets
            WHERE delivered_at IS NULL AND used_at IS NULL AND created_at > :givenUpBefore
            """)
    Optional<LocalDateTime> findOldestWaitingSince(@Param("givenUpBefore") LocalDateTime givenUpBefore);
}
