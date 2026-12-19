package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * How many days ago the cleanup job last finished: 0 after tonight's run, 1 during the day before it. A failure
 * is only written to the log, so this is what tells that the tables stopped being cleaned.
 */
@Component
public class CleanupMetrics implements MeterBinder {
    static final String LAST_RUN_AGE = "brazilbank.cleanup.last.run.age";

    private final JobHistory history;

    public CleanupMetrics(JobHistory history) {
        this.history = history;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder(LAST_RUN_AGE, history, CleanupMetrics::daysSinceLastRun)
                .description("Days since the cleanup job last finished. Empty before the first run")
                .baseUnit("days")
                .register(registry);
    }

    private static double daysSinceLastRun(JobHistory history) {
        return history.lastCompletedDate(CleanupJobLauncher.NAME, CleanupJobLauncher.RUN_DATE)
                .map(lastRun -> (double) ChronoUnit.DAYS.between(lastRun, LocalDate.now()))
                .orElse(Double.NaN);
    }
}
