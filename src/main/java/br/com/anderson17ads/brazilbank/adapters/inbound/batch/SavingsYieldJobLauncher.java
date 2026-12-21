package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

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

    private final JobStarter jobStarter;
    private final Job job;
    private final JobHistory history;

    public SavingsYieldJobLauncher(JobStarter jobStarter, Job job, JobHistory history) {
        this.jobStarter = jobStarter;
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
        return jobStarter.start(job, parametersOf(yieldDate));
    }

    /**
     * Pays the day without waiting for the end: the answer has the id of the run, to follow it in the history.
     */
    public JobStart launchInBackground(LocalDate yieldDate) {
        return jobStarter.startInBackground(job, parametersOf(yieldDate));
    }

    private static JobParameters parametersOf(LocalDate yieldDate) {
        return new JobParametersBuilder()
                .addString(YIELD_DATE, yieldDate.toString())
                .toJobParameters();
    }

    private List<LocalDate> pendingDates(LocalDate yesterday) {
        LocalDate oldestAllowed = yesterday.minusDays(MAX_CATCH_UP_DAYS - 1);
        LocalDate first = history.lastCompletedDate(NAME, YIELD_DATE)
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
