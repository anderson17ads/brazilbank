package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Running a job by hand through the management port, against the real database and Spring Batch.
 */
class JobsEndpointIntegrationTest extends IntegrationTest {

    private static final LocalDate TEN_DAYS_AGO = LocalDate.now().minusDays(10);
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @LocalManagementPort
    private int managementPort;

    @Test
    void shouldPayAYieldDayTooOldForTheScheduler() {
        // given a savings account opened a month ago; the scheduler only goes back 7 days
        UUID savings = givenSavingsAccount();

        // when
        ResponseEntity<JsonNode> response = runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString());

        // then the run is accepted, and its id tells how it ended
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        JsonNode run = awaitEnd(SavingsYieldJobLauncher.NAME, executionIdOf(response));
        assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(run.path("date").asString()).isEqualTo(TEN_DAYS_AGO.toString());
        assertThat(run.path("started_at").isString()).isTrue();
        assertThat(run.path("ended_at").isString()).isTrue();
        assertThat(yieldDatesOf(savings)).containsExactly(TEN_DAYS_AGO.toString());
    }

    @Test
    void shouldAnswerBeforeTheJobEnds() throws Exception {
        // given a savings account locked by another transaction: the yield job will wait for it
        UUID savings = givenSavingsAccount();
        TransactionTemplate otherTransaction = new TransactionTemplate(transactionManager);

        JsonNode runningRun = otherTransaction.execute(status -> {
            jdbcTemplate.queryForObject("SELECT id FROM accounts WHERE id = ? FOR UPDATE", UUID.class, savings);

            // when: if the call waited for the job, it would wait for this lock and never answer
            ResponseEntity<JsonNode> response = answerWithin(() ->
                    runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString()));

            // then the answer comes while the job is still running
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            JsonNode run = findRun(SavingsYieldJobLauncher.NAME, executionIdOf(response)).getBody();
            assertThat(yieldDatesOf(savings)).isEmpty();
            return run;
        });

        // and the job ends once the lock is released
        assertThat(runningRun.path("status").asString()).isIn("STARTING", "STARTED");
        assertThat(runningRun.has("ended_at")).isFalse();
        JsonNode run = awaitEnd(SavingsYieldJobLauncher.NAME, runningRun.path("execution_id").asLong());
        assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(yieldDatesOf(savings)).containsExactly(TEN_DAYS_AGO.toString());
    }

    @Test
    void shouldNotPayTheSameDayTwice() {
        // given
        UUID savings = givenSavingsAccount();
        awaitEnd(SavingsYieldJobLauncher.NAME,
                executionIdOf(runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString())));

        // when
        ResponseEntity<JsonNode> again = runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString());

        // then Spring Batch says the day is done, without creating another run
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(again.getBody().path("status").asString()).isEqualTo("COMPLETED");
        assertThat(again.getBody().has("execution_id")).isFalse();
        assertThat(yieldDatesOf(savings)).hasSize(1);
    }

    @Test
    void shouldRunTheCleanup() {
        // given
        LocalDateTime longAgo = LocalDateTime.now().minusDays(30);
        jdbcTemplate.update("INSERT INTO outbox_events (id, type, payload, created_at, published_at)"
                + " VALUES (?, 'transfer.completed', '{}', ?, ?)", UUID.randomUUID(), longAgo, longAgo);

        // when
        ResponseEntity<JsonNode> response = runJob(CleanupJobLauncher.NAME, null);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody().path("date").asString()).isEqualTo(LocalDate.now().toString());
        JsonNode run = awaitEnd(CleanupJobLauncher.NAME, executionIdOf(response));
        assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(count("outbox_events")).isZero();
    }

    @Test
    void shouldAnswerNotFoundForARunOfAnotherJobOrThatDoesNotExist() {
        // given
        long cleanupRun = executionIdOf(runJob(CleanupJobLauncher.NAME, null));
        awaitEnd(CleanupJobLauncher.NAME, cleanupRun);

        // when
        ResponseEntity<JsonNode> otherJob = findRun(SavingsYieldJobLauncher.NAME, cleanupRun);
        ResponseEntity<JsonNode> missing = findRun(CleanupJobLauncher.NAME, cleanupRun + 1000);

        // then
        assertThat(otherJob.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldRefuseTheYieldOfToday() {
        // given
        UUID savings = givenSavingsAccount();

        // when
        ResponseEntity<JsonNode> response = runJob(SavingsYieldJobLauncher.NAME, LocalDate.now().toString());

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("message").asString()).contains("date must be before");
        assertThat(yieldDatesOf(savings)).isEmpty();
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownJob() {
        // when
        ResponseEntity<JsonNode> response = runJob("dropEverythingJob", null);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldNotAnswerOnThePublicPort() {
        // when: even with a valid token
        ResponseEntity<String> response = loggedInAs(givenCustomer())
                .postForEntity("/actuator/jobs/" + CleanupJobLauncher.NAME, Collections.emptyMap(), String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM batch_job_instance", Integer.class)).isZero();
    }

    private ResponseEntity<JsonNode> runJob(String name, String date) {
        Object body = date == null ? Collections.emptyMap() : Collections.singletonMap("date", date);
        return http.postForEntity(jobsUrl() + name, body, JsonNode.class);
    }

    private ResponseEntity<JsonNode> findRun(String name, long executionId) {
        return http.getForEntity(jobsUrl() + name + "/" + executionId, JsonNode.class);
    }

    /**
     * Asks for the run until it is no longer running, and answers how it ended.
     */
    private JsonNode awaitEnd(String name, long executionId) {
        return await().atMost(TIMEOUT).until(
                () -> findRun(name, executionId).getBody(),
                run -> !run.path("status").asString().matches("STARTING|STARTED"));
    }

    private static long executionIdOf(ResponseEntity<JsonNode> response) {
        assertThat(response.getBody().path("execution_id").isNumber()).as("execution_id in %s", response.getBody()).isTrue();
        return response.getBody().path("execution_id").asLong();
    }

    private static <T> T answerWithin(Supplier<T> call) {
        try {
            return CompletableFuture.supplyAsync(call).get(TIMEOUT.getSeconds() / 2, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError("No answer while the job was waiting: the call waited for the end of the job", e);
        }
    }

    private String jobsUrl() {
        return "http://localhost:" + managementPort + "/actuator/jobs/";
    }

    private UUID givenSavingsAccount() {
        UUID account = givenAccount(givenCustomer(), "1000.00");
        jdbcTemplate.update("UPDATE accounts SET type = 'SAVINGS', created_at = ? WHERE id = ?",
                LocalDateTime.now().minusMonths(1), account);
        return account;
    }

    private List<String> yieldDatesOf(UUID accountId) {
        return jdbcTemplate.queryForList(
                "SELECT yield_date::text FROM transactions WHERE account_id = ? AND type = 'YIELD'", String.class, accountId
        );
    }
}
