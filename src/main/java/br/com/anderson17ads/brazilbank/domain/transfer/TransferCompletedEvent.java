package br.com.anderson17ads.brazilbank.domain.transfer;

import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Something that already happened: the money of a transfer was moved. Immutable, like the transfer itself.
 */
public class TransferCompletedEvent {
    private final UUID transferId;
    private final UUID sourceAccountId;
    private final UUID targetAccountId;
    private final Money amount;
    private final LocalDateTime occurredAt;

    private TransferCompletedEvent(Transfer transfer) {
        this.transferId = transfer.getId();
        this.sourceAccountId = transfer.getSourceAccountId();
        this.targetAccountId = transfer.getTargetAccountId();
        this.amount = transfer.getAmount();
        this.occurredAt = transfer.getCreatedAt();
    }

    public static TransferCompletedEvent of(Transfer transfer) {
        return new TransferCompletedEvent(transfer);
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

    public Money getAmount() {
        return amount;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
