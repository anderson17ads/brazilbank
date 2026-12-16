package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog.GetOutboxBacklogUseCase;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * The "controller" of the metrics: Prometheus asks, this class calls the use case and translates the answer.
 * Gauges are read only when Prometheus collects them (every 15 seconds), never on each transfer.
 */
@Component
public class OutboxMetrics implements MeterBinder {
    static final String PENDING_EVENTS = "brazilbank.outbox.events.pending";
    static final String OLDEST_PENDING_AGE = "brazilbank.outbox.oldest.pending.age";

    private final GetOutboxBacklogUseCase getOutboxBacklogUseCase;

    public OutboxMetrics(GetOutboxBacklogUseCase getOutboxBacklogUseCase) {
        this.getOutboxBacklogUseCase = getOutboxBacklogUseCase;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder(PENDING_EVENTS, getOutboxBacklogUseCase, useCase -> useCase.execute().getPendingCount())
                .description("Events recorded in the outbox and not sent to RabbitMQ yet")
                .register(registry);

        Gauge.builder(OLDEST_PENDING_AGE, getOutboxBacklogUseCase, OutboxMetrics::oldestPendingAgeInSeconds)
                .description("How long the oldest event not sent yet has been waiting. Grows when sending stops")
                .baseUnit("seconds")
                .register(registry);
    }

    private static double oldestPendingAgeInSeconds(GetOutboxBacklogUseCase useCase) {
        return useCase.execute().oldestPendingAge(LocalDateTime.now()).getSeconds();
    }
}
