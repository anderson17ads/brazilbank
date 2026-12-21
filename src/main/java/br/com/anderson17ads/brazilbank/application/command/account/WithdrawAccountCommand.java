package br.com.anderson17ads.brazilbank.application.command.account;

import java.math.BigDecimal;
import java.util.UUID;

public record WithdrawAccountCommand(
        UUID customerId,
        UUID accountId,
        BigDecimal amount,
        UUID idempotencyKey
) {
}
