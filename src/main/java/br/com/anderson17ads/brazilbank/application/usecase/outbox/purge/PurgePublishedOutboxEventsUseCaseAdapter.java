package br.com.anderson17ads.brazilbank.application.usecase.outbox.purge;

import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * An event already sent has done its job. It is kept for a while only to investigate problems
 * ("was the notification of this transfer sent?"), then deleted, so the table does not grow forever.
 */
public class PurgePublishedOutboxEventsUseCaseAdapter implements PurgePublishedOutboxEventsUseCase {
    private final OutboxMessageRepository outboxMessageRepository;
    private final Duration retention;

    public PurgePublishedOutboxEventsUseCaseAdapter(OutboxMessageRepository outboxMessageRepository, Duration retention) {
        this.outboxMessageRepository = outboxMessageRepository;
        this.retention = retention;
    }

    @Override
    public int execute(int limit) {
        return outboxMessageRepository.deletePublishedBefore(LocalDateTime.now().minus(retention), limit);
    }
}
