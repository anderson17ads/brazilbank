package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;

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
    private RestTestClient publicPort;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    @Test
    void shouldReportEachComponentWithoutItsDetails() {
        // when
        EntityExchangeResult<JsonNode> response = publicPort.get().uri(management("/actuator/health")).exchange().returnResult(JsonNode.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getResponseBody();
        assertThat(body.path("status").asString()).isEqualTo("UP");
        assertThat(body.path("components").path("db").path("status").asString()).isEqualTo("UP");
        assertThat(body.path("components").path("rabbit").path("status").asString()).isEqualTo("UP");
        assertThat(body.path("components").path("db").has("details")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health/liveness", "/actuator/health/readiness"})
    void shouldAnswerTheProbesOfTheOrchestrator(String probe) {
        // when
        EntityExchangeResult<JsonNode> response = publicPort.get().uri(management(probe)).exchange().returnResult(JsonNode.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody().path("status").asString()).isEqualTo("UP");
    }

    @Test
    void shouldNotMakeReadinessDependOnRabbitMq() {
        // when
        EntityExchangeResult<JsonNode> response =
                publicPort.get().uri(management("/actuator/health/readiness")).exchange().returnResult(JsonNode.class);

        // then
        assertThat(response.getResponseBody().path("components").has("db")).isTrue();
        assertThat(response.getResponseBody().path("components").has("rabbit")).isFalse();
    }

    @Test
    void shouldExposeMetricsInPrometheusFormat() {
        // given
        publicPort.get().uri("/accounts").exchange().returnResult(String.class);

        // when
        EntityExchangeResult<String> response = publicPort.get().uri(management("/actuator/prometheus")).exchange().returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody())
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
        String metrics = publicPort.get().uri(management("/actuator/prometheus")).exchange().returnResult(String.class).getResponseBody();

        // then
        assertThat(metricValue(metrics, "brazilbank_outbox_events_pending")).isEqualTo(2.0);
        assertThat(metricValue(metrics, "brazilbank_outbox_oldest_pending_age_seconds")).isBetween(119.0, 150.0);
    }

    @Test
    void shouldReportDaysOfSavingsYieldStillOwed() {
        // given the last day paid was 3 days ago
        savingsYieldJobLauncher.launch(LocalDate.now().minusDays(3));

        // when
        String metrics = publicPort.get().uri(management("/actuator/prometheus")).exchange().returnResult(String.class).getResponseBody();

        // then two days are owed: the day before yesterday and yesterday
        assertThat(metricValue(metrics, "brazilbank_savings_yield_behind_days")).isEqualTo(2.0);
    }

    @Test
    void shouldReportDaysSinceTheLastCleanupThatFinished() {
        // given the cleanup finished 3 days ago, and nothing after it
        cleanupJobLauncher.launch(LocalDate.now().minusDays(3));

        // when
        String metrics = publicPort.get().uri(management("/actuator/prometheus")).exchange().returnResult(String.class).getResponseBody();

        // then
        assertThat(metricValue(metrics, "brazilbank_cleanup_last_run_age_days")).isEqualTo(3.0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/heapdump", "/actuator/beans", "/actuator/configprops"})
    void shouldNotExposeEndpointsThatRevealSecretsOrMemory(String endpoint) {
        // when
        EntityExchangeResult<String> response = publicPort.get().uri(management(endpoint)).exchange().returnResult(String.class);

        // then: not exposed, so not even released by the SecurityConfig
        assertThat(response.getStatus().is2xxSuccessful()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/actuator/prometheus"})
    void shouldNotAnswerHealthAndMetricsOnThePublicPort(String endpoint) {
        // when
        EntityExchangeResult<String> response = loggedInAs(givenCustomer()).get().uri(endpoint).exchange().returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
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
