package br.com.anderson17ads.brazilbank.application.port;

import java.time.LocalDateTime;
import java.util.List;

public interface OutboxMessageRepository {
    /**
     * Oldest messages not sent yet, locked until the current unit of work ends. Messages locked by another
     * application instance are skipped, so two instances never send the same batch.
     */
    List<OutboxMessage> findPendingWithLock(int limit);

    void markAsPublished(List<OutboxMessage> messages);

    /**
     * Reads only the pending events, without locking them: monitoring never delays the sending.
     */
    OutboxBacklog findBacklog();

    /**
     * Deletes up to {@code limit} messages sent before {@code publishedBefore}, oldest first.
     * Pending messages are never deleted.
     *
     * @return how many were deleted; fewer than the limit means there are no more
     */
    int deletePublishedBefore(LocalDateTime publishedBefore, int limit);
}
