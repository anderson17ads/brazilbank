package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Reads the run history Spring Batch keeps in its own tables (V26). It is not business data: it says which days
 * the job finished, so the bank knows which ones are still owed.
 */
public class SavingsYieldJobHistory {
    private static final String LAST_COMPLETED_YIELD_DATE =
            "SELECT MAX(p.STRING_VAL) FROM BATCH_JOB_EXECUTION_PARAMS p"
                    + " JOIN BATCH_JOB_EXECUTION e ON e.JOB_EXECUTION_ID = p.JOB_EXECUTION_ID"
                    + " JOIN BATCH_JOB_INSTANCE i ON i.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID"
                    + " WHERE i.JOB_NAME = ? AND e.STATUS = 'COMPLETED' AND p.KEY_NAME = ?";

    private final JdbcTemplate jdbcTemplate;

    public SavingsYieldJobHistory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * The latest day whose yield was paid by a job that finished. Dates are stored as ISO text (2026-12-17),
     * which sorts in the same order as the dates.
     */
    public Optional<LocalDate> lastCompletedYieldDate() {
        String date = jdbcTemplate.queryForObject(
                LAST_COMPLETED_YIELD_DATE, String.class, SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE
        );
        return Optional.ofNullable(date).map(LocalDate::parse);
    }
}
