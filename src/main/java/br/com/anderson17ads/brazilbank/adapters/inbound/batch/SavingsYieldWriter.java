package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import br.com.anderson17ads.brazilbank.application.command.account.PayDailyYieldCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCase;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The "controller" of the job: receives a chunk of account ids and calls the use case for each one.
 * The whole chunk runs in one database transaction: either every yield of the chunk is recorded, together with
 * the reader's position, or none is.
 */
public class SavingsYieldWriter implements ItemWriter<UUID> {
    private final PayDailyYieldUseCase payDailyYieldUseCase;
    private final LocalDate yieldDate;

    public SavingsYieldWriter(PayDailyYieldUseCase payDailyYieldUseCase, LocalDate yieldDate) {
        this.payDailyYieldUseCase = payDailyYieldUseCase;
        this.yieldDate = yieldDate;
    }

    @Override
    public void write(Chunk<? extends UUID> accountIds) {
        for (UUID accountId : accountIds) {
            payDailyYieldUseCase.execute(new PayDailyYieldCommand(accountId, yieldDate));
        }
    }
}
