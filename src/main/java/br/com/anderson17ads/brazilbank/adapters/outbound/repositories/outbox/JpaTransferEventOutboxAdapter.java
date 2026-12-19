package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaOutboxEventEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransferEventMapper;
import br.com.anderson17ads.brazilbank.adapters.outbound.messages.EventTypes;
import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class JpaTransferEventOutboxAdapter implements TransferEventOutbox {
    private final JpaOutboxEventRepository jpaOutboxEventRepository;
    private final ObjectMapper objectMapper;
    private final OutboxTracing outboxTracing;

    public JpaTransferEventOutboxAdapter(
            JpaOutboxEventRepository jpaOutboxEventRepository,
            ObjectMapper objectMapper,
            OutboxTracing outboxTracing
    ) {
        this.jpaOutboxEventRepository = jpaOutboxEventRepository;
        this.objectMapper = objectMapper;
        this.outboxTracing = outboxTracing;
    }

    /**
     * MANDATORY refuses to run outside a transaction: an event recorded on its own could announce
     * a transfer that was rolled back.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(TransferCompletedEvent event) {
        jpaOutboxEventRepository.save(new JpaOutboxEventEntity(
                EventTypes.TRANSFER_COMPLETED,
                toJson(OutboundTransferEventMapper.toMessage(event)),
                event.getOccurredAt(),
                outboxTracing.currentTraceParent()
        ));
    }

    private String toJson(Object message) {
        try {
            return objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize event " + EventTypes.TRANSFER_COMPLETED, e);
        }
    }
}
