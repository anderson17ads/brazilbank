package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Reads the run history Spring Batch keeps in its own tables (V26). It is not business data: it says which days
 * a job finished, so the bank knows which yield days are still owed and when the last cleanup ran.
 */
public class JobHistory {
    private static final String LAST_COMPLETED_DATE =
            "SELECT MAX(p.STRING_VAL) FROM BATCH_JOB_EXECUTION_PARAMS p"
                    + " JOIN BATCH_JOB_EXECUTION e ON e.JOB_EXECUTION_ID = p.JOB_EXECUTION_ID"
                    + " JOIN BATCH_JOB_INSTANCE i ON i.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID"
                    + " WHERE i.JOB_NAME = ? AND e.STATUS = 'COMPLETED' AND p.KEY_NAME = ?";

    private final JdbcTemplate jdbcTemplate;

    public JobHistory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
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
