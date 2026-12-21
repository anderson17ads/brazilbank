package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Reads the run history Spring Batch keeps in its own tables (V26). It is not business data: it says which days
 * a job finished, so the bank knows which yield days are still owed and when the last cleanup ran.
 */
public class JobHistory {
    private static final String LAST_COMPLETED_DATE =
            "SELECT MAX(p.PARAMETER_VALUE) FROM BATCH_JOB_EXECUTION_PARAMS p"
                    + " JOIN BATCH_JOB_EXECUTION e ON e.JOB_EXECUTION_ID = p.JOB_EXECUTION_ID"
                    + " JOIN BATCH_JOB_INSTANCE i ON i.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID"
                    + " WHERE i.JOB_NAME = ? AND e.STATUS = 'COMPLETED' AND p.PARAMETER_NAME = ?";

    private final JdbcTemplate jdbcTemplate;
    private final JobRepository jobRepository;

    public JobHistory(JdbcTemplate jdbcTemplate, JobRepository jobRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.jobRepository = jobRepository;
    }

    /**
     * A run of the given job, as it is now (running, completed, failed...). Empty when the id does not exist or
     * belongs to another job.
     */
    public Optional<JobExecution> findRun(String jobName, long executionId) {
        return Optional.ofNullable(jobRepository.getJobExecution(executionId))
                .filter(execution -> jobName.equals(execution.getJobInstance().getJobName()));
    }

    /**
     * The latest day, among the runs of the job that finished, found in the given date parameter. Dates are stored as
     * ISO text (2026-12-17), which sorts in the same order as the dates.
     */
    public Optional<LocalDate> lastCompletedDate(String jobName, String dateParameter) {
        String date = jdbcTemplate.queryForObject(LAST_COMPLETED_DATE, String.class, jobName, dateParameter);
        return Optional.ofNullable(date).map(LocalDate::parse);
    }
}
