package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;

import java.util.Optional;

/**
 * What came out of asking for a run in the background: the id of the run that was created, to follow it later, or,
 * when none was created, why (COMPLETED: these parameters already finished; STARTED: they are running elsewhere;
 * UNKNOWN: the run could not be created).
 */
public final class JobStart {
    private final Long executionId;
    private final BatchStatus status;

    private JobStart(Long executionId, BatchStatus status) {
        this.executionId = executionId;
        this.status = status;
    }

    public static JobStart created(JobExecution execution) {
        return new JobStart(execution.getId(), execution.getStatus());
    }

    public static JobStart notCreated(BatchStatus reason) {
        return new JobStart(null, reason);
    }

    public Optional<Long> getExecutionId() {
        return Optional.ofNullable(executionId);
    }

    /**
     * For a created run, its status at the moment it was created (usually STARTING): it keeps changing afterwards.
     */
    public BatchStatus getStatus() {
        return status;
    }
}
