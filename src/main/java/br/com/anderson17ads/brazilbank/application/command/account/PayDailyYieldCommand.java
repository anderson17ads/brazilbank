package br.com.anderson17ads.brazilbank.application.command.account;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Sent by the bank itself (the yield job), not by a customer: that is why there is no customer id.
 */
public class PayDailyYieldCommand {
    private final UUID accountId;
    private final LocalDate yieldDate;

    public PayDailyYieldCommand(UUID accountId, LocalDate yieldDate) {
        this.accountId = accountId;
        this.yieldDate = yieldDate;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public LocalDate getYieldDate() {
        return yieldDate;
    }
}
