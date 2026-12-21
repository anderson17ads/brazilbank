package br.com.anderson17ads.brazilbank.application.command.account;

import java.time.LocalDate;
import java.util.UUID;

public record ListYieldEligibleAccountsCommand(
        LocalDate yieldDate,
        UUID afterId,
        int size
) {
}
