package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * What every job shares: Spring Batch itself (job repository, launcher, builders) and the {@link JobStarter}.
 */
@Configuration
@EnableBatchProcessing
public class BatchConfig {
    @Bean
    public JobStarter jobStarter(JobLauncher jobLauncher) {
        return new JobStarter(jobLauncher);
    }
}
