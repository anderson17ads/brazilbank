package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An immutable entry in an account's history (the base for the statement).
 * Once recorded, a transaction is never changed: corrections are new transactions.
 */
public class Transaction {
    private final UUID id;
    private final UUID accountId;
    private final TransactionType type;
    private final Money amount;
    private final Money balanceAfter;
    private final LocalDateTime createdAt;
    private final UUID transferId;

    public Transaction(
            UUID id,
            UUID accountId,
            TransactionType type,
            Money amount,
            Money balanceAfter,
            LocalDateTime createdAt,
            UUID transferId
    ) {
        this.id = id;
        this.accountId = accountId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.createdAt = createdAt;
        this.transferId = transferId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public TransactionType getType() {
        return type;
    }

    public Money getAmount() {
        return amount;
    }

    public Money getBalanceAfter() {
        return balanceAfter;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * The transfer this transaction belongs to, or null for deposits and withdrawals.
     */
    public UUID getTransferId() {
        return transferId;
    }
}
