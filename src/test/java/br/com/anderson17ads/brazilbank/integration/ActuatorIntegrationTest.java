package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Health and metrics live on the management port, for monitoring tools, and never on the public port of the API.
 */
class ActuatorIntegrationTest extends IntegrationTest {

    @Autowired
    private TestRestTemplate publicPort;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    @Test
    void shouldReportEachComponentWithoutItsDetails() {
        // when
        ResponseEntity<JsonNode> response = publicPort.getForEntity(management("/actuator/health"), JsonNode.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body.path("status").asText()).isEqualTo("UP");
        assertThat(body.path("components").path("db").path("status").asText()).isEqualTo("UP");
        assertThat(body.path("components").path("rabbit").path("status").asText()).isEqualTo("UP");
        assertThat(body.path("components").path("db").has("details")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health/liveness", "/actuator/health/readiness"})
    void shouldAnswerTheProbesOfTheOrchestrator(String probe) {
        // when
        ResponseEntity<JsonNode> response = publicPort.getForEntity(management(probe), JsonNode.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("status").asText()).isEqualTo("UP");
    }

    @Test
    void shouldNotMakeReadinessDependOnRabbitMq() {
        // when
        ResponseEntity<JsonNode> response =
                publicPort.getForEntity(management("/actuator/health/readiness"), JsonNode.class);

        // then
        assertThat(response.getBody().path("components").has("db")).isTrue();
        assertThat(response.getBody().path("components").has("rabbit")).isFalse();
    }

    @Test
    void shouldExposeMetricsInPrometheusFormat() {
        // given
        publicPort.getForEntity("/accounts", String.class);

        // when
        ResponseEntity<String> response = publicPort.getForEntity(management("/actuator/prometheus"), String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .contains("http_server_requests_seconds_count")
                .contains("hikaricp_connections_active")
                .contains("application=\"brazilbank\"");
    }

    @Test
    void shouldReportEventsWaitingInTheOutbox() {
        // given: two events not sent yet (the scheduler is off in tests), the oldest waiting for 2 minutes,
        // and one already sent, which must not count
        givenOutboxEvent(LocalDateTime.now().minusMinutes(2), null);
        givenOutboxEvent(LocalDateTime.now(), null);
        givenOutboxEvent(LocalDateTime.now().minusHours(1), LocalDateTime.now().minusHours(1));

        // when
        String metrics = publicPort.getForObject(management("/actuator/prometheus"), String.class);

        // then
        assertThat(metricValue(metrics, "brazilbank_outbox_events_pending")).isEqualTo(2.0);
        assertThat(metricValue(metrics, "brazilbank_outbox_oldest_pending_age_seconds")).isBetween(119.0, 150.0);
    }

    @Test
    void shouldReportDaysOfSavingsYieldStillOwed() {
        // given the last day paid was 3 days ago
        savingsYieldJobLauncher.launch(LocalDate.now().minusDays(3));

        // when
        String metrics = publicPort.getForObject(management("/actuator/prometheus"), String.class);

        // then two days are owed: the day before yesterday and yesterday
        assertThat(metricValue(metrics, "brazilbank_savings_yield_behind_days")).isEqualTo(2.0);
    }

    @Test
    void shouldReportDaysSinceTheLastCleanupThatFinished() {
        // given the cleanup finished 3 days ago, and nothing after it
        cleanupJobLauncher.launch(LocalDate.now().minusDays(3));

        // when
        String metrics = publicPort.getForObject(management("/actuator/prometheus"), String.class);

        // then
        assertThat(metricValue(metrics, "brazilbank_cleanup_last_run_age_days")).isEqualTo(3.0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/heapdump", "/actuator/beans", "/actuator/configprops"})
    void shouldNotExposeEndpointsThatRevealSecretsOrMemory(String endpoint) {
        // when
        ResponseEntity<String> response = publicPort.getForEntity(management(endpoint), String.class);

        // then: not exposed, so not even released by the SecurityConfig
        assertThat(response.getStatusCode().is2xxSuccessful()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/actuator/prometheus"})
    void shouldNotAnswerHealthAndMetricsOnThePublicPort(String endpoint) {
        // when
        ResponseEntity<String> response = loggedInAs(givenCustomer()).getForEntity(endpoint, String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private String management(String path) {
        return "http://localhost:" + managementPort + path;
    }

    private void givenOutboxEvent(LocalDateTime createdAt, LocalDateTime publishedAt) {
        jdbcTemplate.update(
                "INSERT INTO outbox_events (id, type, payload, created_at, published_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), "transfer.completed", "{}", createdAt, publishedAt
        );
    }

    /**
     * Reads a line like: brazilbank_outbox_events_pending{application="brazilbank",} 2.0
     */
    private static double metricValue(String metrics, String name) {
        Matcher matcher = Pattern.compile("(?m)^" + name + "\\{[^}]*} (\\S+)$").matcher(metrics);
        assertThat(matcher.find()).as("metric %s", name).isTrue();
        return Double.parseDouble(matcher.group(1));
    }
}
