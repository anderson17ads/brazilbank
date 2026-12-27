package br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog;

import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;

public class GetOutboxBacklogService implements GetOutboxBacklogUseCase {
    private final OutboxMessageRepository outboxMessageRepository;

    public GetOutboxBacklogService(OutboxMessageRepository outboxMessageRepository) {
        this.outboxMessageRepository = outboxMessageRepository;
    }

    @Override
    public OutboxBacklog execute() {
        return outboxMessageRepository.findBacklog();
    }
}
