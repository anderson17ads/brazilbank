package br.com.anderson17ads.brazilbank.application.command.account;

import java.math.BigDecimal;
import java.util.UUID;

public class WithdrawAccountCommand {
    private final UUID customerId;
    private final UUID accountId;
    private final BigDecimal amount;
    private final UUID idempotencyKey;

    public WithdrawAccountCommand(UUID customerId, UUID accountId, BigDecimal amount, UUID idempotencyKey) {
        this.customerId = customerId;
        this.accountId = accountId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }
}
