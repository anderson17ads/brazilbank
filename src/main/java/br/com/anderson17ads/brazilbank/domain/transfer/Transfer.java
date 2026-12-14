package br.com.anderson17ads.brazilbank.domain.transfer;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.InvalidTransferException;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Money moved from one account to another. Immutable: once recorded, a transfer is never changed.
 * The amount must be positive (Money already guarantees at most 2 decimal places); whether the source
 * has enough balance is checked by Account.withdraw, which runs before the transfer is saved.
 */
public class Transfer {
    private final UUID id;
    private final UUID sourceAccountId;
    private final UUID targetAccountId;
    private final Money amount;
    private final LocalDateTime createdAt;

    /**
     * Creates a new transfer, validating it and marking when it happened.
     */
    public Transfer(UUID sourceAccountId, UUID targetAccountId, Money amount) {
        this(
                null,
                requirePresent(sourceAccountId, "Source account"),
                requirePresent(targetAccountId, "Target account"),
                requirePositive(amount),
                LocalDateTime.now()
        );

        if (sourceAccountId.equals(targetAccountId)) {
            throw new InvalidTransferException("Source and target accounts must be different");
        }
    }

    /**
     * Rebuilds a transfer that was already recorded (no validation, so stored data is always readable).
     */
    public Transfer(UUID id, UUID sourceAccountId, UUID targetAccountId, Money amount, LocalDateTime createdAt) {
        this.id = id;
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    private static Money requirePositive(Money amount) {
        if (amount == null) {
            throw new InvalidAmountException("Transfer amount is required");
        }
        if (!amount.isPositive()) {
            throw new InvalidAmountException("Transfer amount must be greater than zero");
        }
        return amount;
    }

    private static <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw new InvalidTransferException(String.format("%s is required", field));
        }
        return value;
    }

    public UUID getId() {
        return id;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
