package br.com.anderson17ads.brazilbank.application.command.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.util.Optional;
import java.util.UUID;

public class ListTransactionCommand {
    private final UUID customerId;
    private final UUID accountId;
    private final PageCursor after;
    private final int size;

    /**
     * @param after where the previous page ended; null for the first page
     */
    public ListTransactionCommand(UUID customerId, UUID accountId, PageCursor after, int size) {
        this.customerId = customerId;
        this.accountId = accountId;
        this.after = after;
        this.size = size;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public Optional<PageCursor> getAfter() {
        return Optional.ofNullable(after);
    }

    public int getSize() {
        return size;
    }
}
