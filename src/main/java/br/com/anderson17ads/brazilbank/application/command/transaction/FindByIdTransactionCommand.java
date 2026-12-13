package br.com.anderson17ads.brazilbank.application.command.transaction;

import java.util.UUID;

public class FindByIdTransactionCommand {
    private final UUID accountId;
    private final UUID transactionId;

    public FindByIdTransactionCommand(UUID accountId, UUID transactionId) {
        this.accountId = accountId;
        this.transactionId = transactionId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getTransactionId() {
        return transactionId;
    }
}
