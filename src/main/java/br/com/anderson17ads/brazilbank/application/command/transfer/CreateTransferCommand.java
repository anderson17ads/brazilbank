package br.com.anderson17ads.brazilbank.application.command.transfer;

import java.math.BigDecimal;
import java.util.UUID;

public class CreateTransferCommand {
    private final UUID sourceAccountId;
    private final UUID targetAccountId;
    private final BigDecimal amount;

    public CreateTransferCommand(UUID sourceAccountId, UUID targetAccountId, BigDecimal amount) {
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = amount;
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
