package br.com.anderson17ads.brazilbank.application.command.notification;

import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.util.Optional;
import java.util.UUID;

public class ListNotificationCommand {
    private final UUID requesterId;
    private final UUID customerId;
    private final PageCursor after;
    private final int size;

    /**
     * @param after where the previous page ended; null for the first page
     */
    public ListNotificationCommand(UUID requesterId, UUID customerId, PageCursor after, int size) {
        this.requesterId = requesterId;
        this.customerId = customerId;
        this.after = after;
        this.size = size;
    }

    public UUID getRequesterId() {
        return requesterId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public Optional<PageCursor> getAfter() {
        return Optional.ofNullable(after);
    }

    public int getSize() {
        return size;
    }
}
