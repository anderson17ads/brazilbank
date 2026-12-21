package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecutionException;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.dao.DataAccessException;

/**
 * Runs a job, turning the "could not run" exceptions of Spring Batch into a status. Shared by every job, so all of
 * them react the same way to a run that already finished or is running elsewhere.
 * <p>
 * Two ways to run: {@link #start} waits for the end (the schedulers, which need the result to decide the next day),
 * and {@link #startInBackground} answers as soon as the run is created (a person asking by hand, who should not wait
 * minutes on an open HTTP connection).
 */
public class JobStarter {
    private static final Logger LOGGER = LoggerFactory.getLogger(JobStarter.class);

    private final JobLauncher jobLauncher;
    private final JobLauncher backgroundJobLauncher;

    /**
     * @param jobLauncher           runs the job in the calling thread
     * @param backgroundJobLauncher creates the run and hands it to another thread
     */
    public JobStarter(JobLauncher jobLauncher, JobLauncher backgroundJobLauncher) {
        this.jobLauncher = jobLauncher;
        this.backgroundJobLauncher = backgroundJobLauncher;
    }

    /**
     * @return the status the run ended with; COMPLETED when the same parameters already finished before,
     * STARTED when another run (e.g. another instance) is running them, UNKNOWN when the run could not be created
     */
    public BatchStatus start(Job job, JobParameters parameters) {
        return launch(jobLauncher, job, parameters).getStatus();
    }

    /**
     * The same checks as {@link #start} (they happen before the run is created), but without waiting for the end.
     */
    public JobStart startInBackground(Job job, JobParameters parameters) {
        return launch(backgroundJobLauncher, job, parameters);
    }

    private JobStart launch(JobLauncher launcher, Job job, JobParameters parameters) {
        try {
            return JobStart.created(launcher.run(job, parameters));
        } catch (JobInstanceAlreadyCompleteException e) {
            LOGGER.info("Job already completed for these parameters",
                    StructuredArguments.kv("job", job.getName()), StructuredArguments.kv("parameters", parameters));
            return JobStart.notCreated(BatchStatus.COMPLETED);
        } catch (JobExecutionAlreadyRunningException e) {
            LOGGER.info("Job already running for these parameters",
                    StructuredArguments.kv("job", job.getName()), StructuredArguments.kv("parameters", parameters));
            return JobStart.notCreated(BatchStatus.STARTED);
        } catch (JobExecutionException | DataAccessException e) {
            // e.g. two instances creating the same run at the same moment: the database lets only one through.
            LOGGER.warn("Could not start the job, will retry: {}", e.getMessage(),
                    StructuredArguments.kv("job", job.getName()), StructuredArguments.kv("parameters", parameters));
            return JobStart.notCreated(BatchStatus.UNKNOWN);
        }
    }
}
