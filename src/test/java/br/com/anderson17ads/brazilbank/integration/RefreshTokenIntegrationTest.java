package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidRefreshTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sessions against the real database: renewal, reuse of a stolen token, logout, password change and the races
 * between them.
 */
class RefreshTokenIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";

    @Autowired
    private RestTestClient http;

    @Autowired
    private RefreshAccessTokenUseCase refreshAccessTokenUseCase;

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldRenewTheAccessTokenWithoutThePassword() {
        // given
        JsonNode login = login();

        // when
        EntityExchangeResult<JsonNode> refreshed = refresh(login.path("refresh_token").asString());

        // then: a working access token, and a new refresh token in place of the used one
        assertThat(refreshed.getStatus()).isEqualTo(HttpStatus.OK);
        JsonNode tokens = refreshed.getResponseBody();
        assertThat(tokens.path("expires_in").asLong()).isEqualTo(900);
        assertThat(tokens.path("refresh_token").asString()).isNotEqualTo(login.path("refresh_token").asString());
        assertThat(clientWithToken(tokens.path("access_token").asString()).get().uri("/customers/" + customerId)
                .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE used_at IS NOT NULL", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(DISTINCT family_id) FROM refresh_tokens", Integer.class)).isEqualTo(1);
    }

    @Test
    void shouldKeepOnlyTheHashOfTheRefreshToken() throws Exception {
        // when
        String refreshToken = login().path("refresh_token").asString();

        // then
        String stored = jdbcTemplate.queryForObject("SELECT token_hash FROM refresh_tokens", String.class);
        assertThat(stored).isEqualTo(sha256(refreshToken)).doesNotContain(refreshToken);
    }

    @Test
    void shouldEndTheSessionWhenAUsedRefreshTokenComesBack() {
        // given the customer renewed once; a thief kept the first refresh token
        String stolen = login().path("refresh_token").asString();
        String current = refresh(stolen).getResponseBody().path("refresh_token").asString();

        // when the thief uses it
        EntityExchangeResult<JsonNode> reuse = refresh(stolen);

        // then the session ends: neither the thief nor the customer renews any more
        assertThat(reuse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(current).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldNotEndTheOtherSessionsWhenOneIsReused() {
        // given two devices
        String phone = login().path("refresh_token").asString();
        String laptop = login().path("refresh_token").asString();
        refresh(phone);

        // when
        refresh(phone);

        // then only the phone's session ended
        assertThat(refresh(laptop).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldEndOnlyThisSessionOnLogout() {
        // given
        String phone = login().path("refresh_token").asString();
        String laptop = login().path("refresh_token").asString();

        // when
        EntityExchangeResult<String> logout = logout(phone);

        // then
        assertThat(logout.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(refresh(phone).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(laptop).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldAnswerTheSameToTheLogoutOfAnUnknownToken() {
        assertThat(logout("never-issued").getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void shouldEndEverySessionWhenThePasswordChanges() {
        // given two devices
        String phone = login().path("refresh_token").asString();
        String laptop = login().path("refresh_token").asString();

        // when
        EntityExchangeResult<String> change = loggedInAs(customerId).put().uri("/auth/password")
                .body(Map.of("current_password", PASSWORD, "new_password", "my-new-password-456"))
                .exchange().returnResult(String.class);

        // then
        assertThat(change.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(refresh(phone).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(laptop).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldRefuseTheRefreshTokenOfASessionThatEnded() {
        // given
        String refreshToken = login().path("refresh_token").asString();
        jdbcTemplate.update("UPDATE refresh_tokens SET created_at = ?, expires_at = ?",
                LocalDateTime.now().minusDays(8), LocalDateTime.now().minusSeconds(1));

        // when / then
        assertThat(refresh(refreshToken).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldLetOnlyOneOfTwoSimultaneousRefreshesWithTheSameTokenThrough() throws Exception {
        // given
        String refreshToken = login().path("refresh_token").asString();

        // when
        List<Object> results = Simultaneously.run(2,
                i -> () -> refreshAccessTokenUseCase.execute(new RefreshAccessTokenCommand(refreshToken)));

        // then the second one finds the token already used, and takes it as a reuse: the session ends
        List<AuthTokens> renewed = results.stream()
                .filter(AuthTokens.class::isInstance).map(AuthTokens.class::cast).toList();
        assertThat(renewed).hasSize(1);
        assertThat(results).filteredOn(InvalidRefreshTokenException.class::isInstance).hasSize(1);
        assertThat(refresh(renewed.getFirst().refreshToken()).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldWaitForAPasswordChangeInProgressAndThenRefuseTheRefresh() throws Exception {
        // given a password change in progress: it holds the credential and is about to end every session
        String refreshToken = login().path("refresh_token").asString();
        TransactionTemplate passwordChange = new TransactionTemplate(transactionManager);

        CompletableFuture<Object> refresh = passwordChange.execute(status -> {
            jdbcTemplate.queryForObject("SELECT customer_id FROM credentials WHERE customer_id = ? FOR UPDATE",
                    UUID.class, customerId);

            // when a refresh arrives meanwhile
            CompletableFuture<Object> running = CompletableFuture.supplyAsync(() -> {
                try {
                    return refreshAccessTokenUseCase.execute(new RefreshAccessTokenCommand(refreshToken));
                } catch (InvalidRefreshTokenException e) {
                    return e;
                }
            });

            // then it waits: without the lock, it would rotate now, and its new token would escape the revocation
            assertThatThrownBy(() -> running.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            jdbcTemplate.update("UPDATE refresh_tokens SET revoked_at = now() WHERE customer_id = ?", customerId);
            return running;
        });

        // and once the change is saved, it finds the session ended
        assertThat(refresh.get(10, TimeUnit.SECONDS)).isInstanceOf(InvalidRefreshTokenException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL", Integer.class)).isZero();
    }

    @Test
    void shouldRefuseTheSameTokenHashTwice() {
        // given
        login();
        String hash = jdbcTemplate.queryForObject("SELECT token_hash FROM refresh_tokens", String.class);

        // when / then
        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO refresh_tokens"
                        + " (id, customer_id, family_id, token_hash, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), customerId, UUID.randomUUID(), hash, LocalDateTime.now(),
                LocalDateTime.now().plusDays(1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldDeleteTheTokensOfEndedSessionsInTheCleanup() {
        // given one session that ended and one that did not
        login();
        login();
        jdbcTemplate.update("UPDATE refresh_tokens SET created_at = ?, expires_at = ? WHERE id = "
                        + "(SELECT id FROM refresh_tokens ORDER BY id LIMIT 1)",
                LocalDateTime.now().minusDays(8), LocalDateTime.now().minusDays(1));

        // when
        cleanupJobLauncher.launch(LocalDate.now());

        // then
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE expires_at > now()", Integer.class)).isEqualTo(1);
        assertThat(count("refresh_tokens")).isEqualTo(1);
    }

    private JsonNode login() {
        EntityExchangeResult<JsonNode> response = http.post().uri("/auth/login")
                .body(Map.of("email", EMAIL, "password", PASSWORD)).exchange().returnResult(JsonNode.class);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        return response.getResponseBody();
    }

    private EntityExchangeResult<JsonNode> refresh(String refreshToken) {
        return http.post().uri("/auth/refresh").body(Map.of("refresh_token", refreshToken))
                .exchange().returnResult(JsonNode.class);
    }

    private EntityExchangeResult<String> logout(String refreshToken) {
        return http.post().uri("/auth/logout").body(Map.of("refresh_token", refreshToken))
                .exchange().returnResult(String.class);
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
