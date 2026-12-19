package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaOutboxEventEntity;
import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaOutboxMessageRepositoryAdapter implements OutboxMessageRepository {
    private final JpaOutboxEventRepository jpaOutboxEventRepository;

    public JpaOutboxMessageRepositoryAdapter(JpaOutboxEventRepository jpaOutboxEventRepository) {
        this.jpaOutboxEventRepository = jpaOutboxEventRepository;
    }

    @Override
    public List<OutboxMessage> findPendingWithLock(int limit) {
        return jpaOutboxEventRepository.findPendingWithLock(limit)
                .stream()
                .map(JpaOutboxMessageRepositoryAdapter::toMessage)
                .collect(Collectors.toList());
    }

    @Override
    public void markAsPublished(List<OutboxMessage> messages) {
        List<UUID> ids = messages.stream().map(OutboxMessage::getId).collect(Collectors.toList());
        jpaOutboxEventRepository.markAsPublished(ids, LocalDateTime.now());
    }

    @Override
    public OutboxBacklog findBacklog() {
        return new OutboxBacklog(
                jpaOutboxEventRepository.countByPublishedAtIsNull(),
                jpaOutboxEventRepository.findOldestPendingCreatedAt().orElse(null)
        );
    }

    @Override
    public int deletePublishedBefore(LocalDateTime publishedBefore, int limit) {
        return jpaOutboxEventRepository.deletePublishedBefore(publishedBefore, limit);
    }

    private static OutboxMessage toMessage(JpaOutboxEventEntity entity) {
        return new OutboxMessage(entity.getId(), entity.getType(), entity.getPayload(), entity.getTraceParent());
    }
}
