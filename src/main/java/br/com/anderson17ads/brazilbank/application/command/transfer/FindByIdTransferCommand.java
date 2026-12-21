package br.com.anderson17ads.brazilbank.application.command.transfer;

import java.util.UUID;

public record FindByIdTransferCommand(
        UUID customerId,
        UUID transferId
) {
}
