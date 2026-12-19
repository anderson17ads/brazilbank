package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What every job shares: Spring Batch itself (job repository, launcher, builders), the {@link JobStarter} and the
 * {@link JobHistory}.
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
}
