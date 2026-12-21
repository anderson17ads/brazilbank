package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The cleanup job against the real database: what is deleted, what must stay, and that it deletes in batches.
 * Retention in application.yml: sent outbox events 7 days, Spring Batch history 90 days.
 */
class CleanupIntegrationTest extends IntegrationTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    @Autowired
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Test
    void shouldDeleteOnlyTheEventsSentBeforeTheRetention() {
        // given
        LocalDateTime now = LocalDateTime.now();
        UUID sentLongAgo = givenOutboxEvent(now.minusDays(9), now.minusDays(8));
        UUID sentRecently = givenOutboxEvent(now.minusDays(7), now.minusDays(6));
        UUID stillPending = givenOutboxEvent(now.minusDays(30), null);

        // when
        BatchStatus status = cleanupJobLauncher.launch(TODAY);

        // then
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        assertThat(remaining("outbox_events", "id")).containsExactlyInAnyOrder(sentRecently.toString(), stillPending.toString())
                .doesNotContain(sentLongAgo.toString());
    }

    @Test
    void shouldDeleteOnlyTheLoginAttemptsThatAreNeitherLockedNorCountingFailures() {
        // given
        LocalDateTime now = LocalDateTime.now();
        givenLoginAttempts("a", 2, now.minusMinutes(20), null);        // failures out of the window: delete
        givenLoginAttempts("b", 2, now.minusMinutes(5), null);         // counting failures: keep
        givenLoginAttempts("c", 0, null, now.plusMinutes(10));         // locked: keep
        givenLoginAttempts("d", 0, null, now.minusMinutes(1));         // lock ended: delete
        givenLoginAttempts("e", 0, null, null);                        // nothing at all: delete

        // when
        cleanupJobLauncher.launch(TODAY);

        // then
        assertThat(remaining("login_attempts", "email_hash")).containsExactlyInAnyOrder(hash("b"), hash("c"));
    }

    @Test
    void shouldDeleteInShortTransactionsOfAThousandRows() {
        // given
        LocalDateTime longAgo = LocalDateTime.now().minusDays(30);
        jdbcTemplate.update("INSERT INTO outbox_events (id, type, payload, created_at, published_at)"
                + " SELECT gen_random_uuid(), 'transfer.completed', '{}', ?, ? FROM generate_series(1, 2500)", longAgo, longAgo);

        // when
        cleanupJobLauncher.launch(TODAY);

        // then 1000 + 1000 + 500: three transactions, not one holding 2500 rows
        assertThat(count("outbox_events")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT write_count FROM batch_step_execution WHERE step_name = 'purgeOutboxStep'", Integer.class))
                .isEqualTo(2500);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT commit_count FROM batch_step_execution WHERE step_name = 'purgeOutboxStep'", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void shouldDeleteTheJobRunsFinishedBeforeTheRetentionAndKeepTheRecentOnes() {
        // given an old run (finished 100 days ago) and a recent one
        savingsYieldJobLauncher.launch(TODAY.minusDays(100));
        jdbcTemplate.update("UPDATE batch_job_execution SET end_time = ?", LocalDateTime.now().minusDays(100));
        savingsYieldJobLauncher.launch(TODAY.minusDays(1));

        // when
        BatchStatus status = cleanupJobLauncher.launch(TODAY);

        // then the old run is gone with everything that belonged to it; the recent one and the cleanup itself stay
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        assertThat(jdbcTemplate.queryForList(
                "SELECT p.parameter_value FROM batch_job_execution_params p ORDER BY p.parameter_value", String.class))
                .containsExactly(TODAY.minusDays(1).toString(), TODAY.toString());
        assertThat(count("batch_job_instance")).isEqualTo(2);
        assertThat(count("batch_job_execution")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM batch_step_execution s"
                + " WHERE NOT EXISTS (SELECT 1 FROM batch_job_execution e WHERE e.job_execution_id = s.job_execution_id)",
                Integer.class)).isZero();
    }

    @Test
    void shouldRunOnceADay() {
        // given
        cleanupJobLauncher.launch(TODAY);

        // when
        BatchStatus again = cleanupJobLauncher.launch(TODAY);

        // then
        assertThat(again).isEqualTo(BatchStatus.COMPLETED);
        assertThat(count("batch_job_execution")).isEqualTo(1);
    }

    private UUID givenOutboxEvent(LocalDateTime createdAt, LocalDateTime publishedAt) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO outbox_events (id, type, payload, created_at, published_at) VALUES (?, ?, ?, ?, ?)",
                id, "transfer.completed", "{}", createdAt, publishedAt
        );
        return id;
    }

    private void givenLoginAttempts(String name, int failedCount, LocalDateTime firstFailureAt, LocalDateTime lockedUntil) {
        jdbcTemplate.update(
                "INSERT INTO login_attempts (email_hash, failed_count, first_failure_at, locked_until) VALUES (?, ?, ?, ?)",
                hash(name), failedCount, firstFailureAt, lockedUntil
        );
    }

    /**
     * Any 64 hexadecimal characters will do: the cleanup does not care which e-mail a row belongs to.
     */
    private static String hash(String name) {
        return String.format("%64s", name.chars().mapToObj(Integer::toHexString).reduce("", String::concat))
                .replace(' ', '0');
    }

    private List<String> remaining(String table, String column) {
        return jdbcTemplate.queryForList("SELECT " + column + "::text FROM " + table, String.class);
    }
}
