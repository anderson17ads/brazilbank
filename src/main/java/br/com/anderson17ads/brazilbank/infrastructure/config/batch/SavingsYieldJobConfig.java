package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldAccountReader;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldWriter;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCase;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The savings yield job: one step that reads open savings accounts in chunks and pays each one the yield of the day.
 */
@Configuration
public class SavingsYieldJobConfig {
    private static final String YIELD_DATE_PARAMETER = "#{jobParameters['" + SavingsYieldJobLauncher.YIELD_DATE + "']}";

    @Bean
    public Job savingsYieldJob(JobRepository jobRepository, Step payYieldStep) {
        return new JobBuilder(SavingsYieldJobLauncher.NAME, jobRepository)
                .start(payYieldStep)
                .build();
    }

    /**
     * No retries or skips: an account that fails stops the job, and the next run continues from the last
     * committed chunk. Skipping would leave a customer without the yield of that day and nobody would notice.
     */
    @Bean
    public Step payYieldStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            SavingsYieldAccountReader savingsYieldAccountReader,
            SavingsYieldWriter savingsYieldWriter,
            @Value("${savings.yield.chunk-size}") int chunkSize
    ) {
        return new StepBuilder("payYieldStep", jobRepository)
                .<UUID, UUID>chunk(chunkSize)
                .transactionManager(transactionManager)
                .reader(savingsYieldAccountReader)
                .writer(savingsYieldWriter)
                .build();
    }

    /**
     * Step scope: a new reader for each run, created when the step starts, which is when the yield date is known.
     */
    @Bean
    @StepScope
    public SavingsYieldAccountReader savingsYieldAccountReader(
            ListYieldEligibleAccountsUseCase listYieldEligibleAccountsUseCase,
            @Value(YIELD_DATE_PARAMETER) String yieldDate,
            @Value("${savings.yield.chunk-size}") int chunkSize
    ) {
        return new SavingsYieldAccountReader(listYieldEligibleAccountsUseCase, LocalDate.parse(yieldDate), chunkSize);
    }

    @Bean
    @StepScope
    public SavingsYieldWriter savingsYieldWriter(
            PayDailyYieldUseCase payDailyYieldUseCase,
            @Value(YIELD_DATE_PARAMETER) String yieldDate
    ) {
        return new SavingsYieldWriter(payDailyYieldUseCase, LocalDate.parse(yieldDate));
    }

    @Bean
    public SavingsYieldJobLauncher savingsYieldJobLauncher(
            JobStarter jobStarter,
            @Qualifier("savingsYieldJob") Job savingsYieldJob,
            JobHistory jobHistory
    ) {
        return new SavingsYieldJobLauncher(jobStarter, savingsYieldJob, jobHistory);
    }
}
