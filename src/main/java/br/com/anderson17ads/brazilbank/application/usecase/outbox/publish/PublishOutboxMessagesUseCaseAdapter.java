package br.com.anderson17ads.brazilbank.application.usecase.outbox.publish;

import br.com.anderson17ads.brazilbank.application.port.MessagePublisher;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;

import java.util.List;

public class PublishOutboxMessagesUseCaseAdapter implements PublishOutboxMessagesUseCase {
    static final int BATCH_SIZE = 100;

    private final OutboxMessageRepository outboxMessageRepository;
    private final MessagePublisher messagePublisher;
    private final UnitOfWork unitOfWork;

    public PublishOutboxMessagesUseCaseAdapter(
            OutboxMessageRepository outboxMessageRepository,
            MessagePublisher messagePublisher,
            UnitOfWork unitOfWork
    ) {
        this.outboxMessageRepository = outboxMessageRepository;
        this.messagePublisher = messagePublisher;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public int execute() {
        return unitOfWork.execute(this::publishNextBatch);
    }

    /**
     * Marks the messages only after the broker confirms them. A crash between the two steps sends them again:
     * a message may arrive twice, but is never lost. That is why consumers must be idempotent.
     */
    private int publishNextBatch() {
        List<OutboxMessage> messages = outboxMessageRepository.findPendingWithLock(BATCH_SIZE);
        if (messages.isEmpty()) {
            return 0;
        }
        messagePublisher.publish(messages);
        outboxMessageRepository.markAsPublished(messages);
        return messages.size();
    }
}
