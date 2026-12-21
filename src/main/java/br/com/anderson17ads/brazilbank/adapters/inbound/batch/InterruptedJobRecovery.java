package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Spring Batch writes STARTED when a run begins and the final status when it ends. A process that dies in between
 * (killed, out of memory, machine turned off) leaves the run STARTED forever, and Spring Batch then refuses to run
 * the same parameters again, as if it were still running. This marks such runs FAILED, so the next launch restarts
 * them from the last committed chunk.
 * <p>
 * A run is taken as dead when nothing was written for {@code staleAfter}: a live run updates its step at every chunk
 * commit, so a run of another instance that is still working is left alone.
 */
public class InterruptedJobRecovery {
    private static final Logger LOGGER = LoggerFactory.getLogger(InterruptedJobRecovery.class);
    static final String REASON = "Interrupted: nothing was written for too long, the process probably stopped";

    private final JobExplorer jobExplorer;
    private final JobRepository jobRepository;
    private final Duration staleAfter;

    public InterruptedJobRecovery(JobExplorer jobExplorer, JobRepository jobRepository, Duration staleAfter) {
        this.jobExplorer = jobExplorer;
        this.jobRepository = jobRepository;
        this.staleAfter = staleAfter;
    }

    /**
     * @return how many runs were marked FAILED
     */
    public int markInterruptedRunsAsFailed() {
        LocalDateTime limit = LocalDateTime.now().minus(staleAfter);
        int recovered = 0;
        for (String jobName : jobExplorer.getJobNames()) {
            for (JobExecution execution : jobExplorer.findRunningJobExecutions(jobName)) {
                if (lastActivity(execution).isBefore(limit) && markFailed(execution)) {
                    recovered++;
                }
            }
        }
        return recovered;
    }

    private static LocalDateTime lastActivity(JobExecution execution) {
        LocalDateTime last = execution.getLastUpdated() != null ? execution.getLastUpdated() : execution.getCreateTime();
        for (StepExecution step : execution.getStepExecutions()) {
            if (step.getLastUpdated() != null && step.getLastUpdated().isAfter(last)) {
                last = step.getLastUpdated();
            }
        }
        return last;
    }

    /**
     * Steps first: their update checks the version, so a run that wrote something since it was read (it is alive
     * after all) fails here and is left as it is.
     */
    private boolean markFailed(JobExecution execution) {
        LocalDateTime now = LocalDateTime.now();
        try {
            for (StepExecution step : execution.getStepExecutions()) {
                if (step.getEndTime() == null) {
                    step.setStatus(BatchStatus.FAILED);
                    step.setExitStatus(ExitStatus.FAILED.addExitDescription(REASON));
                    step.setEndTime(now);
                    jobRepository.update(step);
                }
            }
            execution.setStatus(BatchStatus.FAILED);
            execution.setExitStatus(ExitStatus.FAILED.addExitDescription(REASON));
            execution.setEndTime(now);
            jobRepository.update(execution);
        } catch (OptimisticLockingFailureException e) {
            LOGGER.info("Job run is still being updated, leaving it alone",
                    StructuredArguments.kv("job", execution.getJobInstance().getJobName()),
                    StructuredArguments.kv("job_execution_id", execution.getId()));
            return false;
        }
        LOGGER.warn("Job run interrupted, marked as failed so it can be restarted",
                StructuredArguments.kv("job", execution.getJobInstance().getJobName()),
                StructuredArguments.kv("job_execution_id", execution.getId()),
                StructuredArguments.kv("parameters", execution.getJobParameters()));
        return true;
    }
}
