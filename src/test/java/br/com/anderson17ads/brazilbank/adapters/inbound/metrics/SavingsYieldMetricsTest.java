package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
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
class SavingsYieldMetricsTest {

    @Mock
    private JobHistory history;

    private MeterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        new SavingsYieldMetrics(history).bindTo(registry);
    }

    @Test
    void shouldBeZeroWhenYesterdayIsPaid() {
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.now().minusDays(1)));

        assertThat(daysBehind()).isZero();
    }

    @Test
    void shouldCountTheDaysOwedWhenTheJobStoppedPaying() {
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.now().minusDays(4)));

        assertThat(daysBehind()).isEqualTo(3);
    }

    @Test
    void shouldBeEmptyWhenTheJobNeverRan() {
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.empty());

        assertThat(daysBehind()).isNaN();
    }

    private double daysBehind() {
        return registry.get(SavingsYieldMetrics.DAYS_BEHIND).gauge().value();
    }
}
