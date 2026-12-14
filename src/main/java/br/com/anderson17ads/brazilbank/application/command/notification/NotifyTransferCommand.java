package br.com.anderson17ads.brazilbank.application.command.notification;

import java.math.BigDecimal;
import java.util.UUID;

public class NotifyTransferCommand {
    private final UUID transferId;
    private final UUID sourceAccountId;
    private final UUID targetAccountId;
    private final BigDecimal amount;

    public NotifyTransferCommand(UUID transferId, UUID sourceAccountId, UUID targetAccountId, BigDecimal amount) {
        this.transferId = transferId;
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = amount;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public UUID getSourceAccountId() {
        return sourceAccountId;
    }

    public UUID getTargetAccountId() {
        return targetAccountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
