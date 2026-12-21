package br.com.anderson17ads.brazilbank.application.command.transaction;

import java.util.UUID;

public record FindByIdTransactionCommand(
        UUID customerId,
        UUID accountId,
        UUID transactionId
) {
}
