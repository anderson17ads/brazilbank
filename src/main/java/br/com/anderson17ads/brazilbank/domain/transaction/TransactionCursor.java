package br.com.anderson17ads.brazilbank.domain.transaction;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Position in the statement: "the transactions older than this one". The statement is ordered by created_at and,
 * for transactions created at the same instant, by id; so both are needed to know exactly where a page ends.
 */
public final class TransactionCursor {
    private final LocalDateTime createdAt;
    private final UUID id;

    private TransactionCursor(LocalDateTime createdAt, UUID id) {
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.id = Objects.requireNonNull(id, "id");
    }

    public static TransactionCursor of(LocalDateTime createdAt, UUID id) {
        return new TransactionCursor(createdAt, id);
    }

    public static TransactionCursor after(Transaction transaction) {
        return new TransactionCursor(transaction.getCreatedAt(), transaction.getId());
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public UUID getId() {
        return id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TransactionCursor)) {
            return false;
        }
        TransactionCursor other = (TransactionCursor) o;
        return createdAt.equals(other.createdAt) && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(createdAt, id);
    }
}
