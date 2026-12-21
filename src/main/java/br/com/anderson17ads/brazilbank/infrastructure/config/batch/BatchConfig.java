package br.com.anderson17ads.brazilbank.infrastructure.config.batch;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.InterruptedJobRecovery;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStarter;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.support.TaskExecutorJobOperator;
import org.springframework.batch.core.repository.ExecutionContextSerializer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.dao.JacksonExecutionContextStringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

/**
 * What every job shares: the {@link JobStarter}, the {@link JobHistory} and the {@link InterruptedJobRecovery}.
 * Spring Batch itself (job repository and job operator) comes from Spring Boot. No @EnableBatchProcessing: since
 * Spring Boot 3 it turns that configuration off, together with the spring.batch.* properties.
 */
@Configuration
public class BatchConfig {
    private static final String BACKGROUND_THREAD_PREFIX = "job-";

    @Bean
    public JobStarter jobStarter(JobOperator jobOperator, JobRepository jobRepository) throws Exception {
        return new JobStarter(jobOperator, backgroundJobOperator(jobRepository));
    }

    /**
     * The execution context (e.g. where the reader stopped) is saved as JSON, as Spring Batch 4 did. Since Spring
     * Batch 5 the default is Java serialization: it could not read the runs saved before (a failed day would no longer
     * restart), and reading Java objects back from a database is a known attack path. Spring Boot uses this bean
     * instead of the default. Jackson 3 since Spring Batch 6; it still reads what the Jackson 2 version wrote.
     */
    @Bean
    public ExecutionContextSerializer executionContextSerializer() {
        return new JacksonExecutionContextStringSerializer();
    }

    @Bean
    public JobHistory jobHistory(JdbcTemplate jdbcTemplate, JobRepository jobRepository) {
        return new JobHistory(jdbcTemplate, jobRepository);
    }

    /**
     * Creates the run in the calling thread (so "already completed" and "already running" are still answered at once)
     * and runs it in a new thread. Not a bean: the only JobOperator bean stays the one that waits, used by the
     * schedulers and by Spring Batch's own tools.
     * <p>
     * A new thread per run, with no pool: runs by hand are rare. Daemon threads: stopping the application does not wait
     * for a job (the database would already be closed); the run left STARTED is marked FAILED by the
     * {@link InterruptedJobRecovery}, and running the same day again continues from the last chunk.
     */
    private static JobOperator backgroundJobOperator(JobRepository jobRepository) throws Exception {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor(BACKGROUND_THREAD_PREFIX);
        executor.setDaemon(true);

        TaskExecutorJobOperator operator = new TaskExecutorJobOperator();
        operator.setJobRepository(jobRepository);
        // Required, but only used to find a job by its name; this operator always receives the job itself
        operator.setJobRegistry(new MapJobRegistry());
        operator.setTaskExecutor(executor);
        operator.afterPropertiesSet();
        return operator;
    }

    @Bean
    public InterruptedJobRecovery interruptedJobRecovery(
            JobRepository jobRepository,
            @Value("${jobs.recovery.stale-after}") Duration staleAfter
    ) {
        return new InterruptedJobRecovery(jobRepository, staleAfter);
    }
}
