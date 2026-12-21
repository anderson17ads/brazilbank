package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@ConditionalOnProperty("cleanup.scheduler.enabled")
public class CleanupScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(CleanupScheduler.class);

    private final CleanupJobLauncher cleanupJobLauncher;

    public CleanupScheduler(CleanupJobLauncher cleanupJobLauncher) {
        this.cleanupJobLauncher = cleanupJobLauncher;
    }

    /**
     * Once a day, at a quiet hour.
     */
    @Scheduled(cron = "${cleanup.scheduler.cron}")
    public void deleteOldRows() {
        try {
            cleanupJobLauncher.launch(LocalDate.now());
        } catch (RuntimeException e) {
            LOGGER.error("Could not run the cleanup job, will retry tomorrow", e);
            RunFailure.markInTrace(e);
        }
    }
}
