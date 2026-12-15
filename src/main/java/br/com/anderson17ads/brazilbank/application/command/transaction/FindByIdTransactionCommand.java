package br.com.anderson17ads.brazilbank.application.command.transaction;

import java.util.UUID;

public class FindByIdTransactionCommand {
    private final UUID customerId;
    private final UUID accountId;
    private final UUID transactionId;

    public FindByIdTransactionCommand(UUID customerId, UUID accountId, UUID transactionId) {
        this.customerId = customerId;
        this.accountId = accountId;
        this.transactionId = transactionId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getTransactionId() {
        return transactionId;
    }
}
