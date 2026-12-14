package br.com.anderson17ads.brazilbank.domain.notification;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A message to a customer about something that happened in one of their accounts. Immutable.
 */
public class Notification {
    private final UUID id;
    private final UUID customerId;
    private final UUID transferId;
    private final NotificationType type;
    private final String message;
    private final LocalDateTime createdAt;

    /**
     * Creates a new notification, marking when it happened.
     */
    public Notification(UUID customerId, UUID transferId, NotificationType type, String message) {
        this(null, customerId, transferId, type, message, LocalDateTime.now());
    }

    /**
     * Rebuilds a notification that was already recorded.
     */
    public Notification(
            UUID id,
            UUID customerId,
            UUID transferId,
            NotificationType type,
            String message,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.customerId = customerId;
        this.transferId = transferId;
        this.type = type;
        this.message = message;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
