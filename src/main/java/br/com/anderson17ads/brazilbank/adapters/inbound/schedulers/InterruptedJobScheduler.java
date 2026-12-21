package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.InterruptedJobRecovery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty("jobs.recovery.scheduler.enabled")
public class InterruptedJobScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(InterruptedJobScheduler.class);

    private final InterruptedJobRecovery interruptedJobRecovery;

    public InterruptedJobScheduler(InterruptedJobRecovery interruptedJobRecovery) {
        this.interruptedJobRecovery = interruptedJobRecovery;
    }

    /**
     * Shortly after the application starts (when a run of the process that died is found) and then every few
     * minutes (a run of another instance that died). The jobs' own schedulers then restart what was marked.
     */
    @Scheduled(initialDelayString = "${jobs.recovery.scheduler.initial-delay}",
            fixedDelayString = "${jobs.recovery.scheduler.delay}")
    public void markInterruptedRuns() {
        try {
            interruptedJobRecovery.markInterruptedRunsAsFailed();
        } catch (RuntimeException e) {
            LOGGER.error("Could not look for interrupted job runs, will retry", e);
            RunFailure.markInTrace(e);
        }
    }
}
