package br.com.anderson17ads.brazilbank.application.command.account;

import br.com.anderson17ads.brazilbank.domain.account.AccountType;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateAccountCommand(
        BigDecimal balance,
        UUID customerId,
        AccountType type
) {
}
