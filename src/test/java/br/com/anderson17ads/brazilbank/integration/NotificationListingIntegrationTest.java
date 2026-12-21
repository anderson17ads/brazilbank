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
 * The notifications are read by cursor, like the statement.
 */
class NotificationListingIntegrationTest extends IntegrationTest {

    @Test
    void shouldNotRepeatOrSkipNotificationsWhenPagingThroughIdenticalTimestamps() {
        // given 30 notifications created at the same instant: only the id tells them apart
        UUID customer = givenCustomer();
        givenNotifications(customer, 30, "TIMESTAMP '2025-09-30 01:07:05.123456'");

        // when
        List<String> ids = new ArrayList<>();
        RestTestClient client = loggedInAs(customer);
        String cursor = null;
        do {
            JsonNode body = page(client, customer, cursor, 7).getResponseBody();
            body.get("content").forEach(notification -> ids.add(notification.get("id").asString()));
            cursor = body.get("next_cursor").isNull() ? null : body.get("next_cursor").asString();
        } while (cursor != null);

        // then
        assertThat(ids).hasSize(30).doesNotHaveDuplicates();
    }

    @Test
    void shouldContinueAfterTheCursorNewestFirst() {
        // given 5 notifications, one per minute (message "n" = the n-th oldest)
        UUID customer = givenCustomer();
        givenNotifications(customer, 5, "TIMESTAMP '2025-09-30 00:00:00' + n * INTERVAL '1 minute'");
        RestTestClient client = loggedInAs(customer);

        // when
        JsonNode first = page(client, customer, null, 2).getResponseBody();
        JsonNode second = page(client, customer, first.get("next_cursor").asString(), 2).getResponseBody();

        // then
        assertThat(first.get("content").findValuesAsString("message")).containsExactly("5", "4");
        assertThat(second.get("content").findValuesAsString("message")).containsExactly("3", "2");
        assertThat(second.get("next_cursor").isNull()).isFalse();
    }

    @Test
    void shouldAnswerBadRequestWhenTheCursorWasChanged() {
        // given
        UUID customer = givenCustomer();

        // when
        EntityExchangeResult<JsonNode> response = page(loggedInAs(customer), customer, "changed", 10);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private static EntityExchangeResult<JsonNode> page(RestTestClient client, UUID customer, String cursor, int size) {
        String path = cursor == null
                ? "/customers/{id}/notifications?size={size}"
                : "/customers/{id}/notifications?size={size}&cursor={cursor}";
        return client.get().uri(path, customer, size, cursor).exchange().returnResult(JsonNode.class);
    }

    /**
     * One transfer and one TRANSFER_SENT notification per n = 1..count, with message "n" and the creation time given
     * as SQL (may use n). Notifications need real transfers (foreign key), which need two accounts.
     */
    private void givenNotifications(UUID customer, int count, String createdAt) {
        UUID source = givenAccount(customer, "0.00");
        UUID target = givenAccount(customer, "0.00");
        jdbcTemplate.update("WITH t AS ("
                + "  INSERT INTO transfers (id, source_account_id, target_account_id, amount, created_at, idempotency_key) "
                + "  SELECT gen_random_uuid(), ?, ?, n, now(), gen_random_uuid() FROM generate_series(1, ?) n "
                + "  RETURNING id, amount) "
                + "INSERT INTO notifications (id, customer_id, transfer_id, type, message, created_at) "
                + "SELECT gen_random_uuid(), ?, t.id, 'TRANSFER_SENT', CAST(t.amount AS integer)::text, "
                + createdAt.replace("n *", "CAST(t.amount AS integer) *") + " FROM t",
                source, target, count, customer);
    }
}
