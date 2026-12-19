package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Running a job by hand through the management port, against the real database and Spring Batch.
 */
class JobsEndpointIntegrationTest extends IntegrationTest {

    private static final LocalDate TEN_DAYS_AGO = LocalDate.now().minusDays(10);

    @Autowired
    private TestRestTemplate http;

    @LocalManagementPort
    private int managementPort;

    @Test
    void shouldPayAYieldDayTooOldForTheScheduler() {
        // given a savings account opened a month ago; the scheduler only goes back 7 days
        UUID savings = givenSavingsAccount();

        // when
        ResponseEntity<JsonNode> response = runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString());

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("status").asText()).isEqualTo("COMPLETED");
        assertThat(yieldDatesOf(savings)).containsExactly(TEN_DAYS_AGO.toString());
    }

    @Test
    void shouldNotPayTheSameDayTwice() {
        // given
        UUID savings = givenSavingsAccount();
        runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString());

        // when
        ResponseEntity<JsonNode> again = runJob(SavingsYieldJobLauncher.NAME, TEN_DAYS_AGO.toString());

        // then Spring Batch says the day is done, without running it
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(again.getBody().path("status").asText()).isEqualTo("COMPLETED");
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
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("date").asText()).isEqualTo(LocalDate.now().toString());
        assertThat(count("outbox_events")).isZero();
    }

    @Test
    void shouldRefuseTheYieldOfToday() {
        // given
        UUID savings = givenSavingsAccount();

        // when
        ResponseEntity<JsonNode> response = runJob(SavingsYieldJobLauncher.NAME, LocalDate.now().toString());

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("message").asText()).contains("date must be before");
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
        return http.postForEntity("http://localhost:" + managementPort + "/actuator/jobs/" + name, body, JsonNode.class);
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
