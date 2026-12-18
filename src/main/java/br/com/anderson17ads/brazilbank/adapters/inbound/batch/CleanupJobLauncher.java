package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;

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
        JobParameters parameters = new JobParametersBuilder()
                .addString(RUN_DATE, runDate.toString())
                .toJobParameters();
        return jobStarter.start(job, parameters);
    }
}
