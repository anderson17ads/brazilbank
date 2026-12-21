package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.InterruptedJobRecovery;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.SimpleJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

/**
 * What every job shares: Spring Batch itself (job repository, launcher, builders), the {@link JobStarter}, the
 * {@link JobHistory} and the {@link InterruptedJobRecovery}.
 */
@Configuration
@EnableBatchProcessing
public class BatchConfig {
    private static final String BACKGROUND_THREAD_PREFIX = "job-";

    @Bean
    public JobStarter jobStarter(JobLauncher jobLauncher, JobRepository jobRepository) throws Exception {
        return new JobStarter(jobLauncher, backgroundJobLauncher(jobRepository));
    }

    @Bean
    public JobHistory jobHistory(JdbcTemplate jdbcTemplate, JobExplorer jobExplorer) {
        return new JobHistory(jdbcTemplate, jobExplorer);
    }

    /**
     * Creates the run in the calling thread (so "already completed" and "already running" are still answered at once)
     * and runs it in a new thread. Not a bean: the only JobLauncher bean stays the one that waits, used by the
     * schedulers and by Spring Batch's own tools.
     * <p>
     * A new thread per run, with no pool: runs by hand are rare. Daemon threads: stopping the application does not wait
     * for a job (the database would already be closed); the run left STARTED is marked FAILED by the
     * {@link InterruptedJobRecovery}, and running the same day again continues from the last chunk.
     */
    private static JobLauncher backgroundJobLauncher(JobRepository jobRepository) throws Exception {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor(BACKGROUND_THREAD_PREFIX);
        executor.setDaemon(true);

        SimpleJobLauncher launcher = new SimpleJobLauncher();
        launcher.setJobRepository(jobRepository);
        launcher.setTaskExecutor(executor);
        launcher.afterPropertiesSet();
        return launcher;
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
