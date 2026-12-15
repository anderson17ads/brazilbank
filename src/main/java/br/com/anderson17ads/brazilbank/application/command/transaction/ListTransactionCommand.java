package br.com.anderson17ads.brazilbank.application.command.transaction;

import java.util.UUID;

public class ListTransactionCommand {
    private final UUID customerId;
    private final UUID accountId;
    private final int page;
    private final int size;

    public ListTransactionCommand(UUID customerId, UUID accountId, int page, int size) {
        this.customerId = customerId;
        this.accountId = accountId;
        this.page = page;
        this.size = size;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }
}
