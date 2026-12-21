package br.com.anderson17ads.brazilbank.application.command.account;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Sent by the bank itself (the yield job), not by a customer: that is why there is no customer id.
 */
public record PayDailyYieldCommand(
        UUID accountId,
        LocalDate yieldDate
) {
}
