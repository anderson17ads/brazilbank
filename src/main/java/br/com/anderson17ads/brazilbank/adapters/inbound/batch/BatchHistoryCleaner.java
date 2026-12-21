package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Deletes old runs from the tables where Spring Batch keeps its history (V26). Like {@link JobHistory},
 * this is not business data: it is the record of the jobs themselves.
 * Spring Batch has no API to delete history, so this follows the foreign keys by hand: contexts and parameters first,
 * then the runs, and at last the job instances left without runs.
 */
public class BatchHistoryCleaner {
    private static final String OLD_RUNS = """
            SELECT JOB_EXECUTION_ID FROM BATCH_JOB_EXECUTION
            WHERE END_TIME < :finishedBefore ORDER BY JOB_EXECUTION_ID LIMIT :limit
            """;
    private static final String[] DELETE_RUNS = {
            """
            DELETE FROM BATCH_STEP_EXECUTION_CONTEXT WHERE STEP_EXECUTION_ID IN
                (SELECT STEP_EXECUTION_ID FROM BATCH_STEP_EXECUTION WHERE JOB_EXECUTION_ID IN (:ids))
            """,
            "DELETE FROM BATCH_STEP_EXECUTION WHERE JOB_EXECUTION_ID IN (:ids)",
            "DELETE FROM BATCH_JOB_EXECUTION_CONTEXT WHERE JOB_EXECUTION_ID IN (:ids)",
            "DELETE FROM BATCH_JOB_EXECUTION_PARAMS WHERE JOB_EXECUTION_ID IN (:ids)",
            "DELETE FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID IN (:ids)",
            """
            DELETE FROM BATCH_JOB_INSTANCE i WHERE NOT EXISTS
                (SELECT 1 FROM BATCH_JOB_EXECUTION e WHERE e.JOB_INSTANCE_ID = i.JOB_INSTANCE_ID)
            """
    };

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public BatchHistoryCleaner(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Only runs that ended (END_TIME filled): a run in progress, like the cleanup itself, is never touched.
     *
     * @return how many runs were deleted; fewer than {@code limit} means there are no more
     */
    public int deleteRunsFinishedBefore(LocalDateTime finishedBefore, int limit) {
        List<Long> ids = jdbcTemplate.queryForList(OLD_RUNS, new MapSqlParameterSource()
                .addValue("finishedBefore", Timestamp.valueOf(finishedBefore))
                .addValue("limit", limit), Long.class);
        if (ids.isEmpty()) {
            return 0;
        }

        MapSqlParameterSource parameters = new MapSqlParameterSource("ids", ids);
        for (String delete : DELETE_RUNS) {
            jdbcTemplate.update(delete, parameters);
        }
        return ids.size();
    }
}
