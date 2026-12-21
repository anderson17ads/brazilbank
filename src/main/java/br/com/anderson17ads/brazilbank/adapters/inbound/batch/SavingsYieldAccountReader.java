package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import br.com.anderson17ads.brazilbank.application.command.account.ListYieldEligibleAccountsCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCase;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemStreamReader;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Hands the job one account id at a time, reading them from the database a page at a time ("after id X",
 * never an offset). Remembers the last id it handed out: Spring Batch saves it with each committed chunk, so a
 * job restarted after a failure continues from there instead of reading everything again.
 */
public class SavingsYieldAccountReader implements ItemStreamReader<UUID> {
    static final String LAST_READ_ID = "lastReadId";

    private final ListYieldEligibleAccountsUseCase listYieldEligibleAccountsUseCase;
    private final LocalDate yieldDate;
    private final int pageSize;
    private final Deque<UUID> page = new ArrayDeque<>();
    private UUID lastReadId;
    private boolean lastPageRead;

    public SavingsYieldAccountReader(
            ListYieldEligibleAccountsUseCase listYieldEligibleAccountsUseCase,
            LocalDate yieldDate,
            int pageSize
    ) {
        this.listYieldEligibleAccountsUseCase = listYieldEligibleAccountsUseCase;
        this.yieldDate = yieldDate;
        this.pageSize = pageSize;
    }

    /**
     * Called when the step starts. On a restart, the context holds what {@link #update} saved last time.
     */
    @Override
    public void open(ExecutionContext executionContext) {
        if (executionContext.containsKey(LAST_READ_ID)) {
            lastReadId = UUID.fromString(executionContext.getString(LAST_READ_ID));
        }
    }

    /**
     * @return the next account id, or null when there are no more (that is how Spring Batch knows the step ended)
     */
    @Override
    public UUID read() {
        if (page.isEmpty() && !lastPageRead) {
            readNextPage();
        }
        if (page.isEmpty()) {
            return null;
        }
        lastReadId = page.poll();
        return lastReadId;
    }

    /**
     * Called after each chunk is written, in the same database transaction that commits it.
     */
    @Override
    public void update(ExecutionContext executionContext) {
        if (lastReadId != null) {
            executionContext.putString(LAST_READ_ID, lastReadId.toString());
        }
    }

    @Override
    public void close() {
        page.clear();
    }

    private void readNextPage() {
        List<UUID> ids = listYieldEligibleAccountsUseCase.execute(
                new ListYieldEligibleAccountsCommand(yieldDate, lastReadId, pageSize)
        );
        page.addAll(ids);
        lastPageRead = ids.size() < pageSize;
    }
}
