package br.com.anderson17ads.brazilbank.application.command.account;

import java.util.UUID;

public class CloseAccountCommand {
    private final UUID customerId;
    private final UUID accountId;

    public CloseAccountCommand(UUID customerId, UUID accountId) {
        this.customerId = customerId;
        this.accountId = accountId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAccountId() {
        return accountId;
    }
}
