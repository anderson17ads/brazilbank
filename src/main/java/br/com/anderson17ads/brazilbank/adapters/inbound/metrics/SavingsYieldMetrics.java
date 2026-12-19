package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * How many days of savings yield are owed: 0 when yesterday is paid. It grows when the job fails or does not
 * run, which a "job failed" counter would miss.
 */
@Component
public class SavingsYieldMetrics implements MeterBinder {
    static final String DAYS_BEHIND = "brazilbank.savings.yield.behind";

    private final JobHistory history;

    public SavingsYieldMetrics(JobHistory history) {
        this.history = history;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder(DAYS_BEHIND, history, SavingsYieldMetrics::daysBehind)
                .description("Days of savings yield not paid yet, up to yesterday. Empty before the first run")
                .baseUnit("days")
                .register(registry);
    }

    private static double daysBehind(JobHistory history) {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        return history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)
                .map(lastPaid -> (double) Math.max(0, ChronoUnit.DAYS.between(lastPaid, yesterday)))
                .orElse(Double.NaN);
    }
}
