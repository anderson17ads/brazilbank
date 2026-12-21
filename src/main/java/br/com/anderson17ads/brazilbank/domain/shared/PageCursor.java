package br.com.anderson17ads.brazilbank.domain.shared;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Position in a list ordered newest first ("the items older than this one"), such as the statement or the
 * notifications. The list is ordered by created_at and, for items created at the same instant, by id; so both are
 * needed to know exactly where a page ends.
 */
public final class PageCursor {
    private final LocalDateTime createdAt;
    private final UUID id;

    private PageCursor(LocalDateTime createdAt, UUID id) {
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.id = Objects.requireNonNull(id, "id");
    }

    /**
     * The position right after the item with this creation time and id.
     */
    public static PageCursor of(LocalDateTime createdAt, UUID id) {
        return new PageCursor(createdAt, id);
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
        if (!(o instanceof PageCursor)) {
            return false;
        }
        PageCursor other = (PageCursor) o;
        return createdAt.equals(other.createdAt) && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(createdAt, id);
    }
}
