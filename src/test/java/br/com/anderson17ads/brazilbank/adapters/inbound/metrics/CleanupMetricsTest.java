package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CleanupMetricsTest {

    @Mock
    private JobHistory history;

    private MeterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        new CleanupMetrics(history).bindTo(registry);
    }

    @Test
    void shouldBeZeroWhenTheCleanupRanToday() {
        givenLastRun(Optional.of(LocalDate.now()));

        assertThat(daysSinceLastRun()).isZero();
    }

    @Test
    void shouldCountTheDaysSinceTheLastCleanupThatFinished() {
        givenLastRun(Optional.of(LocalDate.now().minusDays(3)));

        assertThat(daysSinceLastRun()).isEqualTo(3);
    }

    @Test
    void shouldBeEmptyWhenTheCleanupNeverRan() {
        givenLastRun(Optional.empty());

        assertThat(daysSinceLastRun()).isNaN();
    }

    private void givenLastRun(Optional<LocalDate> date) {
        when(history.lastCompletedDate(CleanupJobLauncher.NAME, CleanupJobLauncher.RUN_DATE)).thenReturn(date);
    }

    private double daysSinceLastRun() {
        return registry.get(CleanupMetrics.LAST_RUN_AGE).gauge().value();
    }
}
