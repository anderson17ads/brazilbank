package br.com.anderson17ads.brazilbank.application.command.account;

import java.util.UUID;

public class ListAccountCommand {
    private final UUID customerId;
    private final int page;
    private final int size;

    public ListAccountCommand(UUID customerId, int page, int size) {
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
