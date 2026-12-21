package br.com.anderson17ads.brazilbank.application.command.transfer;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransferCommand(
        UUID customerId,
        UUID sourceAccountId,
        UUID targetAccountId,
        BigDecimal amount,
        UUID idempotencyKey
) {
}
