package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@ConditionalOnProperty("savings.yield.scheduler.enabled")
public class SavingsYieldScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SavingsYieldScheduler.class);

    private final SavingsYieldJobLauncher savingsYieldJobLauncher;

    public SavingsYieldScheduler(SavingsYieldJobLauncher savingsYieldJobLauncher) {
        this.savingsYieldJobLauncher = savingsYieldJobLauncher;
    }

    /**
     * Runs every hour, not once a day: when yesterday is already paid it does nothing, and when a run failed
     * or the application was down at midnight, the next hour tries again.
     */
    @Scheduled(cron = "${savings.yield.scheduler.cron}")
    public void payPendingYields() {
        try {
            savingsYieldJobLauncher.launchPending(LocalDate.now());
        } catch (RuntimeException e) {
            LOGGER.error("Could not pay the savings yield, will retry", e);
            RunFailure.markInTrace(e);
        }
    }
}
