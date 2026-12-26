package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedSessionRevocation;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.JwtAccessTokenIssuerAdapter;
import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Access tokens refused before they expire, when their session ends: logout, password change, reuse of a refresh
 * token. Against the real database and Redis, including Redis losing the answer or not answering at all.
 */
class SessionRevocationIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";
    private static final String NEW_PASSWORD = "my-new-password-456";

    @Autowired
    private RestTestClient http;

    @Autowired
    private LogoutUseCase logoutUseCase;

    @Autowired
    private RefreshAccessTokenUseCase refreshAccessTokenUseCase;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private CacheManager cacheManager;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldRefuseTheAccessTokenOfASessionRightAfterItsLogout() {
        // given two sessions (two devices), both working: the first one's answer is now cached as "active"
        JsonNode phone = login();
        JsonNode laptop = login();
        assertThat(readOwnData(phone)).isEqualTo(HttpStatus.OK);

        // when the phone logs out
        assertThat(logout(phone.path("refresh_token").asString()).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        // then its access token stops working at once, though it has not expired; the laptop goes on
        assertThat(readOwnData(phone)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(readOwnData(laptop)).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRefuseEveryAccessTokenOfTheCustomerAfterAPasswordChange() {
        // given
        JsonNode phone = login();
        JsonNode laptop = login();

        // when the laptop changes the password
        assertThat(clientWithToken(accessTokenOf(laptop)).put().uri("/auth/password")
                .body(Map.of("current_password", PASSWORD, "new_password", NEW_PASSWORD))
                .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        // then every access token stops working, the laptop's own included; a new login works
        assertThat(readOwnData(phone)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(readOwnData(laptop)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(readOwnData(login(NEW_PASSWORD))).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRefuseTheThiefsAccessTokenWhenTheStolenRefreshTokenIsReused() {
        // given a thief who renewed with a stolen refresh token, and got an access token of their own
        JsonNode customer = login();
        String stolen = customer.path("refresh_token").asString();
        JsonNode thief = refresh(stolen).getResponseBody();
        assertThat(readOwnData(thief)).isEqualTo(HttpStatus.OK);

        // when the customer uses the same refresh token: a reuse, the session ends
        assertThat(refresh(stolen).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // then the thief's access token stops working too, not only their refresh token
        assertThat(readOwnData(thief)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(readOwnData(customer)).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldKeepTheAnswerInRedisForAShortTime() {
        // given
        JsonNode session = login();
        UUID sessionId = jdbcTemplate.queryForObject("SELECT family_id FROM refresh_tokens", UUID.class);
        String key = "session-revocations::" + sessionId;

        // when
        readOwnData(session);
        boolean activeRevoked = cachedAnswer(sessionId).revoked();
        logout(session.path("refresh_token").asString());
        boolean endedRevoked = cachedAnswer(sessionId).revoked();

        // then: the API reaches these keys (otherwise every request would quietly go to the database)
        assertThat(activeRevoked).isFalse();
        assertThat(endedRevoked).isTrue();
        assertThat(RedisContainer.asAdmin().getExpire(key)).isBetween(1L, 60L);
    }

    @Test
    void shouldNotLetTheActiveAnswerOfAnotherSessionOpenAnEndedOne() {
        // given an active session and an ended one, both answered in the cache
        JsonNode active = login();
        JsonNode ended = login();
        readOwnData(active);
        logout(ended.path("refresh_token").asString());
        List<UUID> sessions = jdbcTemplate.queryForList(
                "SELECT DISTINCT family_id FROM refresh_tokens WHERE revoked_at IS NULL", UUID.class);
        UUID activeSession = sessions.getFirst();
        UUID endedSession = jdbcTemplate.queryForObject(
                "SELECT DISTINCT family_id FROM refresh_tokens WHERE revoked_at IS NOT NULL", UUID.class);

        // when someone with the password of Redis copies the encrypted "active" into the ended session's key
        byte[] activeAnswer = RedisContainer.asAdmin().execute((RedisCallback<byte[]>) connection ->
                connection.stringCommands().get(key(activeSession)));
        RedisContainer.asAdmin().execute((RedisCallback<Object>) connection ->
                connection.stringCommands().set(key(endedSession), activeAnswer));

        // then the answer is of another session: refused, and the database says it ended
        assertThat(readOwnData(ended)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(readOwnData(active)).isEqualTo(HttpStatus.OK);
    }

    private CachedSessionRevocation cachedAnswer(UUID sessionId) {
        return await().atMost(Duration.ofSeconds(5)).until(() -> cacheManager.getCache("session-revocations")
                .get(sessionId.toString(), CachedSessionRevocation.class), answer -> answer != null);
    }

    private static byte[] key(UUID sessionId) {
        return ("session-revocations::" + sessionId).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void shouldStillRefuseTheTokenWhenRedisLostTheAnswer() {
        // given an ended session
        JsonNode session = login();
        logout(session.path("refresh_token").asString());

        // when Redis loses everything (it keeps nothing on disk, and evicts keys when it is full)
        RedisContainer.asAdmin().execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true);

        // then the database, which is the truth, still says it ended
        assertThat(readOwnData(session)).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAskTheDatabaseWhileRedisDoesNotAnswer() {
        // given an ended session and an active one
        JsonNode ended = login();
        JsonNode active = login();
        logout(ended.path("refresh_token").asString());

        // when Redis stops answering
        String containerId = RedisContainer.getInstance().getContainerId();
        RedisContainer.getInstance().getDockerClient().pauseContainerCmd(containerId).exec();
        try {
            // then the answers come from the database: neither an ended session gets in, nor the API goes down
            for (int request = 0; request < 3; request++) {
                assertThat(readOwnData(ended)).isEqualTo(HttpStatus.UNAUTHORIZED);
                assertThat(readOwnData(active)).isEqualTo(HttpStatus.OK);
            }
        } finally {
            RedisContainer.getInstance().getDockerClient().unpauseContainerCmd(containerId).exec();
        }
    }

    @Test
    void shouldRefuseASignedTokenWithoutASession() {
        // given tokens signed with our key, as an older version issued them or as someone with the key could forge
        String withoutSession = signed(null);
        String withoutValidSession = signed("not-a-session");

        // when / then
        assertThat(clientWithToken(withoutSession).get().uri("/customers/" + customerId).exchange()
                .returnResult(String.class).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(clientWithToken(withoutValidSession).get().uri("/customers/" + customerId).exchange()
                .returnResult(String.class).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(clientWithToken(signed(UUID.randomUUID().toString())).get().uri("/customers/" + customerId)
                .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRefuseTheAccessTokenOfARefreshThatRacedTheLogout() throws Exception {
        for (int round = 0; round < 5; round++) {
            // given
            String refreshToken = login().path("refresh_token").asString();

            // when a refresh and a logout of the same session arrive together
            List<Object> results = Simultaneously.run(2, i -> () -> {
                if (i == 0) {
                    return refreshAccessTokenUseCase.execute(new RefreshAccessTokenCommand(refreshToken));
                }
                logoutUseCase.execute(new LogoutCommand(refreshToken));
                return "logged out";
            });

            // then, whichever came first, an access token the refresh got belongs to the ended session
            results.stream().filter(AuthTokens.class::isInstance).map(AuthTokens.class::cast).forEach(tokens ->
                    assertThat(clientWithToken(tokens.accessToken().value()).get().uri("/customers/" + customerId)
                            .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        }
    }

    private HttpStatus readOwnData(JsonNode session) {
        return HttpStatus.valueOf(clientWithToken(accessTokenOf(session)).get().uri("/customers/" + customerId)
                .exchange().returnResult(String.class).getStatus().value());
    }

    private static String accessTokenOf(JsonNode session) {
        return session.path("access_token").asString();
    }

    private JsonNode login() {
        return login(PASSWORD);
    }

    private JsonNode login(String password) {
        EntityExchangeResult<JsonNode> response = http.post().uri("/auth/login")
                .body(Map.of("email", EMAIL, "password", password)).exchange().returnResult(JsonNode.class);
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

    private String signed(String sessionId) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(JwtAccessTokenIssuerAdapter.ISSUER)
                .subject(customerId.toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900));
        if (sessionId != null) {
            claims.claim(JwtAccessTokenIssuerAdapter.SESSION_CLAIM, sessionId);
        }
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }
}
