package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaOutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaOutboxEventRepository extends JpaRepository<JpaOutboxEventEntity, UUID> {
    @Query(
            value = "SELECT * FROM outbox_events WHERE published_at IS NULL "
                    + "ORDER BY created_at, id LIMIT :limit FOR UPDATE SKIP LOCKED",
            nativeQuery = true
    )
    List<JpaOutboxEventEntity> findPendingWithLock(@Param("limit") int limit);

    @Modifying
    @Query("UPDATE JpaOutboxEventEntity e SET e.publishedAt = :publishedAt WHERE e.id IN :ids")
    void markAsPublished(@Param("ids") List<UUID> ids, @Param("publishedAt") LocalDateTime publishedAt);

    /**
     * PostgreSQL has no "DELETE ... LIMIT": the subquery picks the batch, using the partial index of the events
     * already sent (V28). A small batch keeps each transaction short and the table available.
     */
    @Modifying
    @Transactional
    @Query(
            value = "DELETE FROM outbox_events WHERE id IN (SELECT id FROM outbox_events "
                    + "WHERE published_at < :publishedBefore ORDER BY published_at LIMIT :limit)",
            nativeQuery = true
    )
    int deletePublishedBefore(@Param("publishedBefore") LocalDateTime publishedBefore, @Param("limit") int limit);

    /**
     * Both queries below filter by "published_at IS NULL", so they use the partial index of the pending events
     * and do not read the history of events already sent.
     */
    long countByPublishedAtIsNull();

    @Query("SELECT MIN(e.createdAt) FROM JpaOutboxEventEntity e WHERE e.publishedAt IS NULL")
    Optional<LocalDateTime> findOldestPendingCreatedAt();
}
