package br.com.anderson17ads.brazilbank.application.command.notification;

import java.math.BigDecimal;
import java.util.UUID;

public record NotifyTransferCommand(
        UUID transferId,
        UUID sourceAccountId,
        UUID targetAccountId,
        BigDecimal amount
) {
}
