package br.com.anderson17ads.brazilbank.integration;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The statement is read by cursor: each page starts right after the last transaction of the previous one.
 */
class StatementIntegrationTest extends IntegrationTest {

    @Test
    void shouldNotRepeatOrSkipTransactionsWhenPagingThroughIdenticalTimestamps() {
        // given 50 transactions created at the same instant: only the id tells them apart
        UUID customer = givenCustomer();
        UUID account = givenAccount(customer, "0.00");
        givenDeposits(account, 50, "TIMESTAMP '2025-09-30 01:07:05.123456'");

        // when
        List<String> ids = readWholeStatement(loggedInAs(customer), account, 7);

        // then
        assertThat(ids).hasSize(50).doesNotHaveDuplicates();
    }

    @Test
    void shouldNotRepeatATransactionWhenANewOneArrivesWhilePaging() {
        // given 10 transactions, one per minute, and the first page of 4 already read
        UUID customer = givenCustomer();
        UUID account = givenAccount(customer, "0.00");
        givenDeposits(account, 10, "TIMESTAMP '2025-09-30 00:00:00' + n * INTERVAL '1 minute'");
        RestTestClient client = loggedInAs(customer);
        JsonNode first = page(client, account, null, 4).getResponseBody();

        // when a deposit arrives before the next page is read
        givenDeposits(account, 1, "TIMESTAMP '2025-10-01 00:00:00'");
        JsonNode second = page(client, account, first.get("next_cursor").asString(), 4).getResponseBody();

        // then the second page continues where the first ended. With "skip 4", the new deposit would push the
        // 4th transaction to the 5th place, and it would show again on the second page.
        List<String> firstIds = first.get("content").findValuesAsString("id");
        List<String> secondIds = second.get("content").findValuesAsString("id");
        assertThat(secondIds).hasSize(4).doesNotContainAnyElementsOf(firstIds);
        assertThat(second.get("content").get(0).get("balance_after").asInt()).isEqualTo(6);
    }

    @Test
    void shouldEndWithoutAnEmptyPageWhenTheStatementFillsTheLastPage() {
        // given
        UUID customer = givenCustomer();
        UUID account = givenAccount(customer, "0.00");
        givenDeposits(account, 4, "TIMESTAMP '2025-09-30 00:00:00' + n * INTERVAL '1 minute'");
        RestTestClient client = loggedInAs(customer);

        // when
        JsonNode first = page(client, account, null, 2).getResponseBody();
        JsonNode last = page(client, account, first.get("next_cursor").asString(), 2).getResponseBody();

        // then
        assertThat(last.get("content")).hasSize(2);
        assertThat(last.get("next_cursor").isNull()).isTrue();
    }

    @Test
    void shouldNotShowTransactionsOfAnotherAccountWhenTheCursorCameFromIt() {
        // given a cursor taken from the statement of another account of the same customer
        UUID customer = givenCustomer();
        UUID checking = givenAccount(customer, "0.00");
        UUID other = givenAccount(customer, "0.00");
        givenDeposits(checking, 3, "TIMESTAMP '2025-09-30 00:00:00' + n * INTERVAL '1 minute'");
        givenDeposits(other, 3, "TIMESTAMP '2025-09-30 00:00:00' + n * INTERVAL '1 minute'");
        RestTestClient client = loggedInAs(customer);
        String cursorOfOther = page(client, other, null, 1).getResponseBody().get("next_cursor").asString();

        // when
        JsonNode body = page(client, checking, cursorOfOther, 10).getResponseBody();

        // then: the cursor only says where to start; the account is the one in the URL
        assertThat(body.get("content").findValuesAsString("account_id")).containsOnly(checking.toString());
    }

    @Test
    void shouldAnswerBadRequestWhenTheCursorWasChanged() {
        // given
        UUID customer = givenCustomer();
        UUID account = givenAccount(customer, "0.00");

        // when
        EntityExchangeResult<JsonNode> response = page(loggedInAs(customer), account, "changed", 10);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private List<String> readWholeStatement(RestTestClient client, UUID account, int size) {
        List<String> ids = new ArrayList<>();
        String cursor = null;
        do {
            JsonNode body = page(client, account, cursor, size).getResponseBody();
            body.get("content").forEach(transaction -> ids.add(transaction.get("id").asString()));
            cursor = body.get("next_cursor").isNull() ? null : body.get("next_cursor").asString();
        } while (cursor != null);
        return ids;
    }

    private static EntityExchangeResult<JsonNode> page(RestTestClient client, UUID account, String cursor, int size) {
        String path = cursor == null
                ? "/accounts/{id}/transactions?size={size}"
                : "/accounts/{id}/transactions?size={size}&cursor={cursor}";
        return client.get().uri(path, account, size, cursor).exchange().returnResult(JsonNode.class);
    }

    /**
     * Deposits n = 1..count, of 1.00 each, with balance_after = n and the creation time given as SQL (may use n).
     */
    private void givenDeposits(UUID account, int count, String createdAt) {
        int already = count("transactions");
        jdbcTemplate.update("INSERT INTO transactions "
                + "(id, account_id, type, amount, balance_after, created_at, idempotency_key) "
                + "SELECT gen_random_uuid(), ?, 'DEPOSIT', 1, n + ?, " + createdAt + ", gen_random_uuid() "
                + "FROM generate_series(1, ?) n", account, countOf(account), count);
        assertThat(count("transactions")).isEqualTo(already + count);
    }

    private int countOf(UUID account) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM transactions WHERE account_id = ?", Integer.class, account);
    }
}
