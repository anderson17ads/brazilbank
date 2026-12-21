package br.com.anderson17ads.brazilbank.application.command.account;

import java.math.BigDecimal;
import java.util.UUID;

public record DepositAccountCommand(
        UUID customerId,
        UUID accountId,
        BigDecimal amount,
        UUID idempotencyKey
) {
}
