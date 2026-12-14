package br.com.anderson17ads.brazilbank.application.command.transfer;

import java.math.BigDecimal;
import java.util.UUID;

public class CreateTransferCommand {
    private final UUID sourceAccountId;
    private final UUID targetAccountId;
    private final BigDecimal amount;
    private final UUID idempotencyKey;

    public CreateTransferCommand(UUID sourceAccountId, UUID targetAccountId, BigDecimal amount, UUID idempotencyKey) {
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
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

    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }
}
