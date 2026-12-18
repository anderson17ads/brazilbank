package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionException;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.dao.DataAccessException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts the savings yield job, one run per day of yield. The day is the job parameter, so Spring Batch itself
 * refuses to run the same day twice, and a day that failed is restarted from where it stopped.
 */
public class SavingsYieldJobLauncher {
    public static final String NAME = "savingsYieldJob";
    public static final String YIELD_DATE = "yieldDate";

    /**
     * How far back missed days are paid (e.g. the application was down at midnight). A limit, so a lost
     * history never makes the job pay months at once by mistake.
     */
    static final int MAX_CATCH_UP_DAYS = 7;

    private static final Logger LOGGER = LoggerFactory.getLogger(SavingsYieldJobLauncher.class);

    private final JobLauncher jobLauncher;
    private final Job job;
    private final SavingsYieldJobHistory history;

    public SavingsYieldJobLauncher(JobLauncher jobLauncher, Job job, SavingsYieldJobHistory history) {
        this.jobLauncher = jobLauncher;
        this.job = job;
        this.history = history;
    }

    /**
     * Pays every day not paid yet, oldest first, up to yesterday (today has not ended). Stops at the first day
     * that does not complete: the next days wait, so no day is ever skipped.
     */
    public void launchPending(LocalDate today) {
        for (LocalDate yieldDate : pendingDates(today.minusDays(1))) {
            if (launch(yieldDate) != BatchStatus.COMPLETED) {
                return;
            }
        }
    }

    /**
     * @return COMPLETED when the day is paid (now or before), STARTED when another instance is paying it,
     * FAILED when the run failed (running it again continues from where it stopped), UNKNOWN when it could not start
     */
    public BatchStatus launch(LocalDate yieldDate) {
        JobParameters parameters = new JobParametersBuilder()
                .addString(YIELD_DATE, yieldDate.toString())
                .toJobParameters();
        try {
            JobExecution execution = jobLauncher.run(job, parameters);
            return execution.getStatus();
        } catch (JobInstanceAlreadyCompleteException e) {
            LOGGER.info("Savings yield already paid", StructuredArguments.kv("yield_date", yieldDate));
            return BatchStatus.COMPLETED;
        } catch (JobExecutionAlreadyRunningException e) {
            LOGGER.info("Savings yield being paid by another run", StructuredArguments.kv("yield_date", yieldDate));
            return BatchStatus.STARTED;
        } catch (JobExecutionException | DataAccessException e) {
            // e.g. two instances creating the same run at the same moment: the database lets only one through.
            LOGGER.warn("Could not start the savings yield job, will retry: {}", e.getMessage(),
                    StructuredArguments.kv("yield_date", yieldDate));
            return BatchStatus.UNKNOWN;
        }
    }

    private List<LocalDate> pendingDates(LocalDate yesterday) {
        LocalDate oldestAllowed = yesterday.minusDays(MAX_CATCH_UP_DAYS - 1);
        LocalDate first = history.lastCompletedYieldDate()
                .map(lastPaid -> lastPaid.plusDays(1))
                .orElse(yesterday);
        if (first.isBefore(oldestAllowed)) {
            first = oldestAllowed;
        }

        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = first; !date.isAfter(yesterday); date = date.plusDays(1)) {
            dates.add(date);
        }
        return dates;
    }
}
