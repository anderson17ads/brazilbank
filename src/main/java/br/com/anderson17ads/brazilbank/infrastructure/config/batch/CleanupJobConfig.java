package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.BatchHistoryCleaner;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.PurgeTasklet;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets.PurgeExpiredPasswordResetsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens.PurgeExpiredRefreshTokensUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices.PurgeExpiredTrustedDevicesUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.purge.PurgePublishedOutboxEventsUseCase;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.IntUnaryOperator;

/**
 * The cleanup job: one step per table that would otherwise grow forever. Each step is a tasklet
 * (a piece of code repeated until it says it finished), not a chunk: there is nothing to read item by item,
 * only "delete the next batch".
 */
@Configuration
public class CleanupJobConfig {
    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final int batchSize;

    public CleanupJobConfig(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            @Value("${cleanup.batch-size}") int batchSize
    ) {
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.batchSize = batchSize;
    }

    @Bean
    public Job cleanupJob(
            Step purgeOutboxStep, Step purgeLoginAttemptsStep, Step purgeRefreshTokensStep,
            Step purgeTrustedDevicesStep, Step purgePasswordResetsStep, Step purgeBatchHistoryStep
    ) {
        return new JobBuilder(CleanupJobLauncher.NAME, jobRepository)
                .start(purgeOutboxStep)
                .next(purgeLoginAttemptsStep)
                .next(purgeRefreshTokensStep)
                .next(purgeTrustedDevicesStep)
                .next(purgePasswordResetsStep)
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
    public Step purgeRefreshTokensStep(PurgeExpiredRefreshTokensUseCase purgeExpiredRefreshTokensUseCase) {
        return purgeStep("purgeRefreshTokensStep", purgeExpiredRefreshTokensUseCase::execute);
    }

    @Bean
    public Step purgeTrustedDevicesStep(PurgeExpiredTrustedDevicesUseCase purgeExpiredTrustedDevicesUseCase) {
        return purgeStep("purgeTrustedDevicesStep", purgeExpiredTrustedDevicesUseCase::execute);
    }

    @Bean
    public Step purgePasswordResetsStep(PurgeExpiredPasswordResetsUseCase purgeExpiredPasswordResetsUseCase) {
        return purgeStep("purgePasswordResetsStep", purgeExpiredPasswordResetsUseCase::execute);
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

    /**
     * Each repetition of the tasklet runs in its own transaction (Spring Batch 5 asks for the transaction manager
     * explicitly; 4.x took it from @EnableBatchProcessing).
     */
    private Step purgeStep(String name, IntUnaryOperator purgeBatch) {
        return new StepBuilder(name, jobRepository)
                .tasklet(new PurgeTasklet(purgeBatch, batchSize), transactionManager)
                .build();
    }
}
