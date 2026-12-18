package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.BatchHistoryCleaner;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.PurgeTasklet;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.purge.PurgePublishedOutboxEventsUseCase;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.JobBuilderFactory;
import org.springframework.batch.core.configuration.annotation.StepBuilderFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.IntUnaryOperator;

/**
 * The cleanup job: three steps, one per table that would otherwise grow forever. Each step is a tasklet
 * (a piece of code repeated until it says it finished), not a chunk: there is nothing to read item by item,
 * only "delete the next batch".
 */
@Configuration
public class CleanupJobConfig {
    private final StepBuilderFactory steps;
    private final int batchSize;

    public CleanupJobConfig(StepBuilderFactory steps, @Value("${cleanup.batch-size}") int batchSize) {
        this.steps = steps;
        this.batchSize = batchSize;
    }

    @Bean
    public Job cleanupJob(
            JobBuilderFactory jobs,
            Step purgeOutboxStep,
            Step purgeLoginAttemptsStep,
            Step purgeBatchHistoryStep
    ) {
        return jobs.get(CleanupJobLauncher.NAME)
                .start(purgeOutboxStep)
                .next(purgeLoginAttemptsStep)
                .next(purgeBatchHistoryStep)
                .build();
    }

    @Bean
    public Step purgeOutboxStep(PurgePublishedOutboxEventsUseCase purgePublishedOutboxEventsUseCase) {
        return purgeStep("purgeOutboxStep", purgePublishedOutboxEventsUseCase::execute);
    }

    @Bean
    public Step purgeLoginAttemptsStep(PurgeInactiveLoginAttemptsUseCase purgeInactiveLoginAttemptsUseCase) {
        return purgeStep("purgeLoginAttemptsStep", purgeInactiveLoginAttemptsUseCase::execute);
    }

    @Bean
    public Step purgeBatchHistoryStep(
            BatchHistoryCleaner batchHistoryCleaner,
            @Value("${cleanup.batch-history-retention}") Duration retention
    ) {
        return purgeStep("purgeBatchHistoryStep",
                limit -> batchHistoryCleaner.deleteRunsFinishedBefore(LocalDateTime.now().minus(retention), limit));
    }

    @Bean
    public BatchHistoryCleaner batchHistoryCleaner(NamedParameterJdbcTemplate namedParameterJdbcTemplate) {
        return new BatchHistoryCleaner(namedParameterJdbcTemplate);
    }

    @Bean
    public CleanupJobLauncher cleanupJobLauncher(JobStarter jobStarter, @Qualifier("cleanupJob") Job cleanupJob) {
        return new CleanupJobLauncher(jobStarter, cleanupJob);
    }

    private Step purgeStep(String name, IntUnaryOperator purgeBatch) {
        return steps.get(name)
                .tasklet(new PurgeTasklet(purgeBatch, batchSize))
                .build();
    }
}
