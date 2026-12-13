package br.com.anderson17ads.brazilbank.application.command.account;

import java.math.BigDecimal;
import java.util.UUID;

public class WithdrawAccountCommand {
    private final UUID accountId;
    private final BigDecimal amount;

    public WithdrawAccountCommand(UUID accountId, BigDecimal amount) {
        this.accountId = accountId;
        this.amount = amount;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
