package br.com.anderson17ads.brazilbank.integration;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The main journey of a customer through the HTTP API, from controller to database.
 */
class ApiFlowIntegrationTest extends IntegrationTest {

    @Autowired
    private RestTestClient http;

    @Test
    void shouldCompleteTheWholeJourneyFromRegistrationToClosing() {
        // registration, login and account opening
        created(post("/customers", "{\"name\": \"Maria Silva\", \"email\": \"Maria@Example.com\", "
                + "\"document\": \"529.982.247-25\", \"phone\": \"11987654321\", \"birth_date\": \"1990-05-15\", "
                + "\"password\": \"my-password-123\"}"));
        JsonNode login = post("/auth/login", "{\"email\": \"maria@example.com\", \"password\": \"my-password-123\"}").getResponseBody();
        http = clientWithToken(login.get("access_token").asString());
        String source = created(post("/accounts", accountBody("100.00")));
        String target = created(post("/accounts", accountBody("0.00")));

        // deposit and transfer: the Location header leads to the new resource
        EntityExchangeResult<JsonNode> deposit = post("/accounts/" + source + "/deposits", "{\"amount\": 50.00}");
        assertThat(followLocation(deposit)).isEqualTo(deposit.getResponseBody());
        EntityExchangeResult<JsonNode> transfer = post("/transfers", String.format(
                "{\"source_account_id\": \"%s\", \"target_account_id\": \"%s\", \"amount\": 150.00}", source, target
        ));
        assertThat(followLocation(transfer)).isEqualTo(transfer.getResponseBody());

        // statement, newest first
        JsonNode statement = http.get().uri("/accounts/{id}/transactions", source).exchange().returnResult(JsonNode.class).getResponseBody();
        assertThat(statement.get("content").findValuesAsString("type")).containsExactly("TRANSFER_OUT", "DEPOSIT");
        assertThat(statement.get("content").get(0).get("balance_after").decimalValue()).isZero();

        // closing: allowed for the empty account, refused for the one with money
        assertThat(delete("/accounts/" + source).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(delete("/accounts/" + target).getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    private EntityExchangeResult<JsonNode> post(String path, String body) {
        return http.post().uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(body)
                .exchange()
                .returnResult(JsonNode.class);
    }

    private EntityExchangeResult<JsonNode> delete(String path) {
        return http.delete().uri(path).exchange().returnResult(JsonNode.class);
    }

    private JsonNode followLocation(EntityExchangeResult<JsonNode> response) {
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CREATED);
        return http.get().uri(response.getResponseHeaders().getLocation().toString()).exchange().returnResult(JsonNode.class).getResponseBody();
    }

    private static String created(EntityExchangeResult<JsonNode> response) {
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CREATED);
        return response.getResponseBody().get("id").asString();
    }

    private static String accountBody(String balance) {
        return String.format("{\"balance\": %s, \"type\": \"CHECKING\"}", balance);
    }
}
