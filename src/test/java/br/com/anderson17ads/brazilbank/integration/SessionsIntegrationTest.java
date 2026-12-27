package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.endSession.EndSessionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The list of sessions and the logout of another device, against the real database: what is an open session, whose
 * it is, and that ending one refuses its tokens at once, even with a renewal of it in progress.
 */
class SessionsIntegrationTest extends IntegrationTest {

    private static final String MARIA = "maria.silva@example.com";
    private static final String JOAO = "joao.pereira@example.com";
    private static final String PHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X)";
    private static final String LAPTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Firefox/146.0";

    @Autowired
    private RestTestClient http;

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EndSessionUseCase endSessionUseCase;

    private UUID maria;

    @BeforeEach
    void setUp() {
        maria = givenCustomer();
        createCustomerUseCase.execute(new CreateCustomerCommand(
                "João Pereira", JOAO, "12345678909", "11900000000", LocalDate.of(1985, 3, 10), PASSWORD
        ));
    }

    @Test
    void shouldListTheOpenSessionsOfTheCustomerWithTheirDevicesLastUsedFirst() {
        // given two devices of Maria, and one of someone else
        login(MARIA, PHONE);
        JsonNode laptop = login(MARIA, LAPTOP);
        login(JOAO, PHONE);

        // when
        JsonNode sessions = sessionsSeenBy(laptop);

        // then
        assertThat(sessions.get("total_elements").asInt()).isEqualTo(2);
        JsonNode first = sessions.get("content").get(0);
        JsonNode second = sessions.get("content").get(1);
        assertThat(first.get("device").asString()).isEqualTo(LAPTOP);
        assertThat(first.get("current").asBoolean()).isTrue();
        assertThat(first.get("started_at").asString()).isEqualTo(first.get("last_used_at").asString());
        assertThat(second.get("device").asString()).isEqualTo(PHONE);
        assertThat(second.get("current").asBoolean()).isFalse();
    }

    @Test
    void shouldKeepTheSameSessionAndItsLoginWhenItIsRenewed() {
        // given
        JsonNode phone = login(MARIA, PHONE);
        JsonNode before = sessionsSeenBy(phone).get("content").get(0);
        jdbcTemplate.update("UPDATE refresh_tokens SET created_at = created_at - INTERVAL '1 hour'");

        // when
        JsonNode renewed = refresh(phone.path("refresh_token").asString()).getResponseBody();

        // then: one session still, the one of the new access token, used again just now
        JsonNode sessions = sessionsSeenBy(renewed);
        assertThat(sessions.get("total_elements").asInt()).isEqualTo(1);
        JsonNode after = sessions.get("content").get(0);
        assertThat(after.get("id").asString()).isEqualTo(before.get("id").asString());
        assertThat(after.get("current").asBoolean()).isTrue();
        assertThat(after.get("device").asString()).isEqualTo(PHONE);
        assertThat(after.get("started_at").asString()).isLessThan(after.get("last_used_at").asString());
    }

    @Test
    void shouldNotListTheSessionsThatEnded() {
        // given one session that logged out, one that expired, and the one that asks
        JsonNode loggedOut = login(MARIA, PHONE);
        http.post().uri("/auth/logout").body(Map.of("refresh_token", loggedOut.path("refresh_token").asString()))
                .exchange().returnResult(String.class);
        JsonNode expired = login(MARIA, PHONE);
        jdbcTemplate.update("UPDATE refresh_tokens SET created_at = now() - INTERVAL '8 days', "
                + "expires_at = now() - INTERVAL '1 day' WHERE family_id = ?", sessionIdOf(expired));
        JsonNode laptop = login(MARIA, LAPTOP);

        // when
        JsonNode sessions = sessionsSeenBy(laptop);

        // then
        assertThat(sessions.get("total_elements").asInt()).isEqualTo(1);
        assertThat(sessions.get("content").get(0).get("device").asString()).isEqualTo(LAPTOP);
    }

    @Test
    void shouldEndAnotherSessionAndRefuseItsTokensAtOnce() {
        // given a lost phone, whose access token works (and is cached as "active")
        JsonNode phone = login(MARIA, PHONE);
        JsonNode laptop = login(MARIA, LAPTOP);
        UUID phoneSession = sessionIdOf(phone);

        // when the laptop ends the phone's session
        HttpStatus ended = end(laptop, phoneSession);

        // then the phone is out, its refresh token too; the laptop goes on
        assertThat(ended).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(sessionsStatus(phone)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(phone.path("refresh_token").asString()).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        JsonNode sessions = sessionsSeenBy(laptop);
        assertThat(sessions.get("total_elements").asInt()).isEqualTo(1);
        assertThat(sessions.get("content").get(0).get("current").asBoolean()).isTrue();
        // and ending it again finds nothing to end
        assertThat(end(laptop, phoneSession)).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswerNotFoundAndEndNothingWhenTheSessionIsOfSomeoneElse() {
        // given
        JsonNode ofMaria = login(MARIA, PHONE);
        JsonNode ofJoao = login(JOAO, LAPTOP);

        // when
        HttpStatus someoneElses = end(ofJoao, sessionIdOf(ofMaria));
        HttpStatus unknown = end(ofJoao, UUID.randomUUID());

        // then
        assertThat(someoneElses).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(unknown).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(sessionsStatus(ofMaria)).isEqualTo(HttpStatus.OK);
        assertThat(refresh(ofMaria.path("refresh_token").asString()).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldWaitForARenewalInProgressAndThenEndTheTokenItCreated() throws Exception {
        // given a renewal of the phone in progress: it holds the credential, has used the token and saved the next
        JsonNode phone = login(MARIA, PHONE);
        UUID session = sessionIdOf(phone);
        TransactionTemplate renewal = new TransactionTemplate(transactionManager);

        CompletableFuture<Void> ending = renewal.execute(status -> {
            jdbcTemplate.queryForObject("SELECT customer_id FROM credentials WHERE customer_id = ? FOR UPDATE",
                    UUID.class, maria);
            jdbcTemplate.update("UPDATE refresh_tokens SET used_at = now() WHERE family_id = ?", session);
            jdbcTemplate.update("INSERT INTO refresh_tokens (id, customer_id, family_id, token_hash, created_at, "
                    + "expires_at) VALUES (?, ?, ?, ?, now(), now() + INTERVAL '7 days')",
                    UUID.randomUUID(), maria, session, "a".repeat(64));

            // when the laptop ends the session meanwhile
            CompletableFuture<Void> running = CompletableFuture.runAsync(
                    () -> endSessionUseCase.execute(new EndSessionCommand(maria, session)));

            // then it waits for the renewal: without the lock it would revoke now only the tokens it can see, and
            // the one being created would escape
            assertThatThrownBy(() -> running.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            return running;
        });

        // and once the renewal is saved, its token is revoked with the rest of the session
        ending.get(10, TimeUnit.SECONDS);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM refresh_tokens WHERE family_id = ? "
                + "AND revoked_at IS NULL", Integer.class, session)).isZero();
    }

    private JsonNode login(String email, String device) {
        EntityExchangeResult<JsonNode> response = http.post().uri("/auth/login").header("User-Agent", device)
                .body(Map.of("email", email, "password", PASSWORD)).exchange().returnResult(JsonNode.class);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        return response.getResponseBody();
    }

    private EntityExchangeResult<JsonNode> refresh(String refreshToken) {
        return http.post().uri("/auth/refresh").body(Map.of("refresh_token", refreshToken))
                .exchange().returnResult(JsonNode.class);
    }

    private JsonNode sessionsSeenBy(JsonNode tokens) {
        EntityExchangeResult<JsonNode> response = clientWithToken(tokens.path("access_token").asString())
                .get().uri("/auth/sessions").exchange().returnResult(JsonNode.class);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        return response.getResponseBody();
    }

    private HttpStatus sessionsStatus(JsonNode tokens) {
        return statusWithToken(tokens.path("access_token").asString());
    }

    private HttpStatus statusWithToken(String accessToken) {
        return HttpStatus.valueOf(clientWithToken(accessToken).get().uri("/auth/sessions")
                .exchange().returnResult(String.class).getStatus().value());
    }

    private HttpStatus end(JsonNode tokens, UUID sessionId) {
        return HttpStatus.valueOf(clientWithToken(tokens.path("access_token").asString())
                .delete().uri("/auth/sessions/" + sessionId).exchange().returnResult(String.class).getStatus().value());
    }

    /**
     * The session of a login is the one the list marks as current for its access token.
     */
    private UUID sessionIdOf(JsonNode tokens) {
        for (JsonNode session : sessionsSeenBy(tokens).get("content")) {
            if (session.get("current").asBoolean()) {
                return UUID.fromString(session.get("id").asString());
            }
        }
        throw new IllegalStateException("The session of this login is not open");
    }
}
