package br.com.anderson17ads.brazilbank.integration;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the generated documentation honest: a new endpoint without description fails here.
 */
class ApiDocumentationIntegrationTest extends IntegrationTest {

    private static final List<String> PUBLIC_OPERATIONS = List.of(
            "post /customers", "post /auth/login", "post /auth/refresh", "post /auth/logout",
            "post /auth/password-reset", "post /auth/password-reset/confirm"
    );
    /** Public, and with nothing to prove: they never answer 401. */
    private static final List<String> NEVER_UNAUTHORIZED = List.of(
            "post /customers", "post /auth/logout", "post /auth/password-reset", "post /auth/password-reset/confirm"
    );
    private static final String ERROR_SCHEMA = "#/components/schemas/ErrorResponse";

    @Autowired
    private RestTestClient http;

    private JsonNode documentation;

    @BeforeEach
    void setUp() {
        documentation = http.get().uri("/v3/api-docs").exchange().returnResult(JsonNode.class).getResponseBody();
    }

    @Test
    void shouldDescribeEveryOperationAndItsErrors() {
        assertThat(documentation.get("paths")).isNotEmpty();

        documentation.get("paths").properties().forEach(path ->
                path.getValue().properties().forEach(operation -> {
                    String name = operation.getKey() + " " + path.getKey();
                    JsonNode responses = operation.getValue().get("responses");

                    assertThat(operation.getValue().path("summary").asString()).as("summary of " + name).isNotEmpty();
                    assertThat(responses.at("/400/content/application~1json/schema/$ref").asString())
                            .as("400 of " + name).isEqualTo(ERROR_SCHEMA);
                    assertThat(responses.has("401")).as("401 of " + name).isEqualTo(!NEVER_UNAUTHORIZED.contains(name));
                    assertThat(operation.getValue().has("security")).as("public " + name)
                            .isEqualTo(PUBLIC_OPERATIONS.contains(name));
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
    void shouldAskForTheTokenUnlessTheOperationIsPublic() {
        assertThat(documentation.at("/components/securitySchemes/access_token/scheme").asString()).isEqualTo("bearer");
        assertThat(documentation.at("/security/0").has("access_token")).isTrue();
        assertThat(documentation.at("/paths/~1auth~1login/post/security")).isEmpty();
    }

    @Test
    void shouldNotAskForTheCustomerIdThatComesFromTheToken() {
        assertThat(documentation.get("paths").findValuesAsString("name"))
                .contains("id", "Idempotency-Key")
                .doesNotContain("customerId", "requesterId");
        assertThat(documentation.at("/components/schemas/AccountRequest/properties").has("customer_id")).isFalse();
    }

    @Test
    void shouldDocumentFieldsAsTheyAppearInTheJson() {
        JsonNode account = documentation.at("/components/schemas/AccountResponse/properties");

        assertThat(account.has("customer_id")).isTrue();
        assertThat(account.has("customerId")).isFalse();
        assertThat(account.at("/created_at/example").asString()).isEqualTo("2025-09-30 01:07:05");
    }

    @Test
    void shouldServeSwaggerUi() {
        // given: the address in the README is a shortcut that redirects to the page
        EntityExchangeResult<Void> shortcut = http.get().uri("/swagger-ui.html").exchange().returnResult(Void.class);
        assertThat(shortcut.getStatus()).isEqualTo(HttpStatus.FOUND);

        // when: the client of the tests does not follow redirects by itself
        EntityExchangeResult<String> page = http.get().uri(shortcut.getResponseHeaders().getLocation())
                .exchange()
                .returnResult(String.class);

        // then
        assertThat(page.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(page.getResponseBody()).contains("swagger-ui");
    }
}
