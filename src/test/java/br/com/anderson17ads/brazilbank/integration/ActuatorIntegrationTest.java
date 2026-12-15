package br.com.anderson17ads.brazilbank.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Health and metrics live on the management port, for monitoring tools, and never on the public port of the API.
 */
class ActuatorIntegrationTest extends IntegrationTest {

    @Autowired
    private TestRestTemplate publicPort;

    @LocalManagementPort
    private int managementPort;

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
}
