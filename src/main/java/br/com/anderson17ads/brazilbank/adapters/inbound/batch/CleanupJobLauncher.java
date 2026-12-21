package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

import java.time.LocalDate;

/**
 * Starts the cleanup job, at most once a day. A day that failed is not restarted: the next day deletes everything
 * that is old by then, failed day included (deleting is safe to repeat).
 */
public class CleanupJobLauncher {
    public static final String NAME = "cleanupJob";
    public static final String RUN_DATE = "runDate";

    private final JobStarter jobStarter;
    private final Job job;

    public CleanupJobLauncher(JobStarter jobStarter, Job job) {
        this.jobStarter = jobStarter;
        this.job = job;
    }

    public BatchStatus launch(LocalDate runDate) {
        return jobStarter.start(job, parametersOf(runDate));
    }

    /**
     * Runs the cleanup without waiting for the end: the answer has the id of the run, to follow it in the history.
     */
    public JobStart launchInBackground(LocalDate runDate) {
        return jobStarter.startInBackground(job, parametersOf(runDate));
    }

    private static JobParameters parametersOf(LocalDate runDate) {
        return new JobParametersBuilder()
                .addString(RUN_DATE, runDate.toString())
                .toJobParameters();
    }
}
