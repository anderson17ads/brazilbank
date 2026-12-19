package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.InterruptedJobRecovery;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

/**
 * What every job shares: Spring Batch itself (job repository, launcher, builders), the {@link JobStarter}, the
 * {@link JobHistory} and the {@link InterruptedJobRecovery}.
 */
@Configuration
@EnableBatchProcessing
public class BatchConfig {
    @Bean
    public JobStarter jobStarter(JobLauncher jobLauncher) {
        return new JobStarter(jobLauncher);
    }

    @Bean
    public JobHistory jobHistory(JdbcTemplate jdbcTemplate) {
        return new JobHistory(jdbcTemplate);
    }

    @Bean
    public InterruptedJobRecovery interruptedJobRecovery(
            JobExplorer jobExplorer,
            JobRepository jobRepository,
            @Value("${jobs.recovery.stale-after}") Duration staleAfter
    ) {
        return new InterruptedJobRecovery(jobExplorer, jobRepository, staleAfter);
    }
}
