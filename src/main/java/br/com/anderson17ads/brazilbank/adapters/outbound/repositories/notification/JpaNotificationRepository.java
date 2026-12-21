package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The listing queries follow the index notifications (customer_id, created_at DESC, id DESC), like the statement:
 * see JpaTransactionRepository for why the comparison is written as a pair.
 */
public interface JpaNotificationRepository extends JpaRepository<JpaNotificationEntity, UUID> {
    boolean existsByTransferId(UUID transferId);

    @NativeQuery("""
            SELECT * FROM notifications WHERE customer_id = CAST(:customerId AS uuid)
            ORDER BY created_at DESC, id DESC LIMIT :limit
            """)
    List<JpaNotificationEntity> findNewest(@Param("customerId") String customerId, @Param("limit") int limit);

    @NativeQuery("""
            SELECT * FROM notifications WHERE customer_id = CAST(:customerId AS uuid)
            AND (created_at, id) < (:createdAt, CAST(:id AS uuid))
            ORDER BY created_at DESC, id DESC LIMIT :limit
            """)
    List<JpaNotificationEntity> findOlderThan(
            @Param("customerId") String customerId,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("id") String id,
            @Param("limit") int limit
    );
}
