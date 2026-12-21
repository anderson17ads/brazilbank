package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The statement queries follow the index transactions (account_id, created_at DESC, id DESC): the database reads
 * the rows already in order and stops after the limit, without sorting or counting.
 */
public interface JpaTransactionRepository extends JpaRepository<JpaTransactionEntity, UUID> {
    @NativeQuery("""
            SELECT * FROM transactions WHERE account_id = CAST(:accountId AS uuid)
            ORDER BY created_at DESC, id DESC LIMIT :limit
            """)
    List<JpaTransactionEntity> findNewest(@Param("accountId") String accountId, @Param("limit") int limit);

    /**
     * "(created_at, id) < (x, y)" compares the pair at once, like words in a dictionary: older, or created at the
     * same instant with a smaller id. Written this way, PostgreSQL jumps straight to that point of the index.
     * Native SQL because JPQL has no such comparison; the ids go as text with CAST, the type PostgreSQL compares.
     */
    @NativeQuery("""
            SELECT * FROM transactions WHERE account_id = CAST(:accountId AS uuid)
            AND (created_at, id) < (:createdAt, CAST(:id AS uuid))
            ORDER BY created_at DESC, id DESC LIMIT :limit
            """)
    List<JpaTransactionEntity> findOlderThan(
            @Param("accountId") String accountId,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("id") String id,
            @Param("limit") int limit
    );

    Optional<JpaTransactionEntity> findByIdAndAccountId(UUID id, UUID accountId);
    Optional<JpaTransactionEntity> findByAccountIdAndIdempotencyKey(UUID accountId, UUID idempotencyKey);

    boolean existsByAccountIdAndYieldDate(UUID accountId, LocalDate yieldDate);

    // Reads the index transactions (account_id, created_at DESC, id DESC) from that moment on
    List<JpaTransactionEntity> findByAccountIdAndCreatedAtGreaterThanEqual(UUID accountId, LocalDateTime since);
}
