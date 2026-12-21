package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty("outbox.scheduler.enabled")
public class OutboxScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxScheduler.class);

    private final PublishOutboxMessagesUseCase publishOutboxMessagesUseCase;

    public OutboxScheduler(PublishOutboxMessagesUseCase publishOutboxMessagesUseCase) {
        this.publishOutboxMessagesUseCase = publishOutboxMessagesUseCase;
    }

    /**
     * Sends batch after batch until nothing is pending. If the broker is down, the events stay in the outbox
     * and the next run tries again.
     */
    @Scheduled(fixedDelayString = "${outbox.scheduler.delay}")
    public void publishPending() {
        try {
            int published;
            do {
                published = publishOutboxMessagesUseCase.execute();
            } while (published > 0);
        } catch (RuntimeException e) {
            LOGGER.warn("Could not publish outbox events, will retry: {}", e.getMessage());
            RunFailure.markInTrace(e);
        }
    }
}
