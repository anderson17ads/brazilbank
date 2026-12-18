package br.com.anderson17ads.brazilbank.application.command.account;

import java.time.LocalDate;
import java.util.UUID;

public class ListYieldEligibleAccountsCommand {
    private final LocalDate yieldDate;
    private final UUID afterId;
    private final int size;

    /**
     * @param afterId the last id of the previous page, or null for the first page
     */
    public ListYieldEligibleAccountsCommand(LocalDate yieldDate, UUID afterId, int size) {
        this.yieldDate = yieldDate;
        this.afterId = afterId;
        this.size = size;
    }

    public LocalDate getYieldDate() {
        return yieldDate;
    }

    public UUID getAfterId() {
        return afterId;
    }

    public int getSize() {
        return size;
    }
}
