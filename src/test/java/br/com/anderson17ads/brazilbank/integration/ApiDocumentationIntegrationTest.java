package br.com.anderson17ads.brazilbank.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the generated documentation honest: a new endpoint without description fails here.
 */
class ApiDocumentationIntegrationTest extends IntegrationTest {

    private static final String ERROR_SCHEMA = "#/components/schemas/ErrorResponse";

    @Autowired
    private TestRestTemplate restTemplate;

    private JsonNode documentation;

    @BeforeEach
    void setUp() {
        documentation = restTemplate.getForObject("/v3/api-docs", JsonNode.class);
    }

    @Test
    void shouldDescribeEveryOperationAndItsErrors() {
        assertThat(documentation.get("paths")).isNotEmpty();

        documentation.get("paths").fields().forEachRemaining(path ->
                path.getValue().fields().forEachRemaining(operation -> {
                    String name = operation.getKey() + " " + path.getKey();
                    JsonNode responses = operation.getValue().get("responses");

                    assertThat(operation.getValue().path("summary").asText()).as("summary of " + name).isNotEmpty();
                    assertThat(responses.at("/400/content/application~1json/schema/$ref").asText())
                            .as("400 of " + name).isEqualTo(ERROR_SCHEMA);
                    if (path.getKey().contains("{")) {
                        assertThat(responses.has("404")).as("404 of " + name).isTrue();
                    }
                    if (operation.getKey().equals("post") && !path.getKey().startsWith("/auth")) {
                        assertThat(responses.has("201")).as("201 of " + name).isTrue();
                        assertThat(responses.has("200")).as("200 of " + name).isFalse();
                    }
                }));
    }

    @Test
    void shouldDocumentFieldsAsTheyAppearInTheJson() {
        JsonNode account = documentation.at("/components/schemas/AccountResponse/properties");

        assertThat(account.has("customer_id")).isTrue();
        assertThat(account.has("customerId")).isFalse();
        assertThat(account.at("/created_at/example").asText()).isEqualTo("2025-09-30 01:07:05");
    }

    @Test
    void shouldServeSwaggerUi() {
        ResponseEntity<String> shortcut = restTemplate.getForEntity("/swagger-ui.html", String.class);
        assertThat(shortcut.getStatusCode()).isEqualTo(HttpStatus.FOUND);

        ResponseEntity<String> page = restTemplate.getForEntity(shortcut.getHeaders().getLocation(), String.class);

        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).contains("swagger-ui");
    }
}
