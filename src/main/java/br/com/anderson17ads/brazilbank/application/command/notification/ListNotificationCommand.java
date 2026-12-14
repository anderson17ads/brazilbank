package br.com.anderson17ads.brazilbank.application.command.notification;

import java.util.UUID;

public class ListNotificationCommand {
    private final UUID customerId;
    private final int page;
    private final int size;

    public ListNotificationCommand(UUID customerId, int page, int size) {
        this.customerId = customerId;
        this.page = page;
        this.size = size;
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
