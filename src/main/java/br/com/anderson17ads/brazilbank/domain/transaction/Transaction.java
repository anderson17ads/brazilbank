package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;

import java.time.LocalDate;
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
    private final UUID idempotencyKey;
    private final LocalDate yieldDate;

    public Transaction(
            UUID id,
            UUID accountId,
            TransactionType type,
            Money amount,
            Money balanceAfter,
            LocalDateTime createdAt,
            UUID transferId,
            UUID idempotencyKey,
            LocalDate yieldDate
    ) {
        this.id = id;
        this.accountId = accountId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.createdAt = createdAt;
        this.transferId = transferId;
        this.idempotencyKey = idempotencyKey;
        this.yieldDate = yieldDate;
    }

    /**
     * Used when a request arrives with the key of this transaction: it must be the same request
     * repeated, not a different one reusing the key by mistake.
     */
    public void requireSameMovement(TransactionType requestedType, Money requestedAmount) {
        if (type != requestedType || !amount.equals(requestedAmount)) {
            throw new IdempotencyKeyReusedException(idempotencyKey);
        }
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

    /**
     * The key chosen by the client to identify a deposit or withdrawal, or null for the two sides
     * of a transfer (the key belongs to the transfer).
     */
    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }

    /**
     * The day a yield refers to, or null for any other type. The payment itself happens after that day ends.
     */
    public LocalDate getYieldDate() {
        return yieldDate;
    }

    /**
     * The day the money counts for (the "value date" of banks): the day it was moved, except for a yield, which
     * counts for the day it refers to. A yield paid late (e.g. two days paid together today) still belongs to its
     * own day, so the balance of the next day includes it and earns on it.
     */
    public LocalDate getValueDate() {
        return type == TransactionType.YIELD ? yieldDate : createdAt.toLocalDate();
    }
}
