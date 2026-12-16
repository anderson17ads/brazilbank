package br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog;

import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;

public class GetOutboxBacklogUseCaseAdapter implements GetOutboxBacklogUseCase {
    private final OutboxMessageRepository outboxMessageRepository;

    public GetOutboxBacklogUseCaseAdapter(OutboxMessageRepository outboxMessageRepository) {
        this.outboxMessageRepository = outboxMessageRepository;
    }

    @Override
    public OutboxBacklog execute() {
        return outboxMessageRepository.findBacklog();
    }
}
