package br.com.anderson17ads.brazilbank.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The main journey of a customer through the HTTP API, from controller to database.
 */
class ApiFlowIntegrationTest extends IntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldCompleteTheWholeJourneyFromRegistrationToClosing() {
        // registration, login and account opening
        String customerId = created(post("/customers", "{\"name\": \"Maria Silva\", \"email\": \"Maria@Example.com\", "
                + "\"document\": \"529.982.247-25\", \"phone\": \"11987654321\", \"birth_date\": \"1990-05-15\", "
                + "\"password\": \"my-password-123\"}"));
        JsonNode login = post("/auth/login", "{\"email\": \"maria@example.com\", \"password\": \"my-password-123\"}").getBody();
        restTemplate = clientWithToken(login.get("access_token").asText());
        String source = created(post("/accounts", accountBody(customerId, "100.00")));
        String target = created(post("/accounts", accountBody(customerId, "0.00")));

        // deposit and transfer: the Location header leads to the new resource
        ResponseEntity<JsonNode> deposit = post("/accounts/" + source + "/deposits", "{\"amount\": 50.00}");
        assertThat(followLocation(deposit)).isEqualTo(deposit.getBody());
        ResponseEntity<JsonNode> transfer = post("/transfers", String.format(
                "{\"source_account_id\": \"%s\", \"target_account_id\": \"%s\", \"amount\": 150.00}", source, target
        ));
        assertThat(followLocation(transfer)).isEqualTo(transfer.getBody());

        // statement, newest first
        JsonNode statement = restTemplate.getForObject("/accounts/{id}/transactions", JsonNode.class, source);
        assertThat(statement.get("content").findValuesAsText("type")).containsExactly("TRANSFER_OUT", "DEPOSIT");
        assertThat(statement.get("content").get(0).get("balance_after").decimalValue()).isZero();

        // closing: allowed for the empty account, refused for the one with money
        assertThat(delete("/accounts/" + source).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(delete("/accounts/" + target).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void shouldNotRepeatOrSkipTransactionsWhenPagingThroughIdenticalTimestamps() {
        // given
        UUID customer = givenCustomer();
        UUID account = givenAccount(customer, "0.00");
        restTemplate = loggedInAs(customer);
        jdbcTemplate.update("INSERT INTO transactions "
                + "(id, account_id, type, amount, balance_after, created_at, idempotency_key) "
                + "SELECT gen_random_uuid(), ?, 'DEPOSIT', 1, n, TIMESTAMP '2025-09-30 01:07:05', gen_random_uuid() "
                + "FROM generate_series(1, 50) n", account);

        // when
        List<String> ids = new ArrayList<>();
        for (int page = 0; page < 8; page++) {
            JsonNode body = restTemplate.getForObject(
                    "/accounts/{id}/transactions?page={page}&size=7", JsonNode.class, account, page
            );
            body.get("content").forEach(transaction -> ids.add(transaction.get("id").asText()));
        }

        // then
        assertThat(ids).hasSize(50).doesNotHaveDuplicates();
    }

    private ResponseEntity<JsonNode> post(String path, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        return restTemplate.postForEntity(path, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> delete(String path) {
        return restTemplate.exchange(path, HttpMethod.DELETE, HttpEntity.EMPTY, JsonNode.class);
    }

    private JsonNode followLocation(ResponseEntity<JsonNode> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return restTemplate.getForObject(response.getHeaders().getLocation().toString(), JsonNode.class);
    }

    private static String created(ResponseEntity<JsonNode> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asText();
    }

    private static String accountBody(String customerId, String balance) {
        return String.format("{\"customer_id\": \"%s\", \"balance\": %s, \"type\": \"CHECKING\"}", customerId, balance);
    }
}
