package br.com.anderson17ads.brazilbank.application.command.transfer;

import java.util.UUID;

public class FindByIdTransferCommand {
    private final UUID customerId;
    private final UUID transferId;

    public FindByIdTransferCommand(UUID customerId, UUID transferId) {
        this.customerId = customerId;
        this.transferId = transferId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getTransferId() {
        return transferId;
    }
}
