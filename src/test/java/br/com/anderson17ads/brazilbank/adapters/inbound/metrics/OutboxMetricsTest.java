package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog.GetOutboxBacklogUseCase;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxMetricsTest {

    @Mock
    private GetOutboxBacklogUseCase getOutboxBacklogUseCase;

    private SimpleMeterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        new OutboxMetrics(getOutboxBacklogUseCase).bindTo(registry);
    }

    @Test
    void shouldReportHowManyEventsArePending() {
        // given
        when(getOutboxBacklogUseCase.execute()).thenReturn(new OutboxBacklog(7, LocalDateTime.now()));

        // when
        double pending = gauge(OutboxMetrics.PENDING_EVENTS).value();

        // then
        assertThat(pending).isEqualTo(7.0);
    }

    @Test
    void shouldReportTheAgeOfTheOldestPendingEventInSeconds() {
        // given
        when(getOutboxBacklogUseCase.execute())
                .thenReturn(new OutboxBacklog(1, LocalDateTime.now().minusSeconds(120)));

        // when
        double age = gauge(OutboxMetrics.OLDEST_PENDING_AGE).value();

        // then
        assertThat(age).isCloseTo(120.0, within(2.0));
        assertThat(gauge(OutboxMetrics.OLDEST_PENDING_AGE).getId().getBaseUnit()).isEqualTo("seconds");
    }

    @Test
    void shouldNotQueryAnythingUntilTheMetricsAreRead() {
        // then: registering the gauges does not touch the database
        verifyNoInteractions(getOutboxBacklogUseCase);
    }

    private Gauge gauge(String name) {
        return registry.get(name).gauge();
    }
}
