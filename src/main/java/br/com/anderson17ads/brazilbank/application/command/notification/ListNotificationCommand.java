package br.com.anderson17ads.brazilbank.application.command.notification;

import java.util.UUID;

public class ListNotificationCommand {
    private final UUID requesterId;
    private final UUID customerId;
    private final int page;
    private final int size;

    public ListNotificationCommand(UUID requesterId, UUID customerId, int page, int size) {
        this.requesterId = requesterId;
        this.customerId = customerId;
        this.page = page;
        this.size = size;
    }

    public UUID getRequesterId() {
        return requesterId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }
}
