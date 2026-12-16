package br.com.anderson17ads.brazilbank.application.port;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * What is waiting in the outbox to be sent. Many pending events may just mean a busy moment;
 * an old pending event means sending has stopped.
 */
public class OutboxBacklog {
    private final long pendingCount;
    private final LocalDateTime oldestPendingCreatedAt;

    public OutboxBacklog(long pendingCount, LocalDateTime oldestPendingCreatedAt) {
        this.pendingCount = pendingCount;
        this.oldestPendingCreatedAt = oldestPendingCreatedAt;
    }

    public static OutboxBacklog empty() {
        return new OutboxBacklog(0, null);
    }

    public long getPendingCount() {
        return pendingCount;
    }

    public Optional<LocalDateTime> getOldestPendingCreatedAt() {
        return Optional.ofNullable(oldestPendingCreatedAt);
    }

    /**
     * How long the oldest pending event has been waiting. Zero when nothing is pending.
     */
    public Duration oldestPendingAge(LocalDateTime now) {
        if (oldestPendingCreatedAt == null || oldestPendingCreatedAt.isAfter(now)) {
            return Duration.ZERO;
        }
        return Duration.between(oldestPendingCreatedAt, now);
    }
}
