package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Trusted devices against the real database: whoever locks the e-mail of a customer on purpose, with wrong passwords,
 * does not lock the customer out of the devices where they already logged in.
 */
class TrustedDeviceIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";

    @Autowired
    private RestTestClient http;

    @Autowired
    private LoginUseCase loginUseCase;

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldLetTheCustomerInFromTheirDeviceWhileSomeoneElseLocksTheEmail() {
        // given a device where the customer logged in, and someone who then locks the e-mail
        String deviceToken = login(PASSWORD, null).getResponseBody().path("device_token").asString();
        lockTheEmail();
        assertThat(login(PASSWORD, null).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        // when
        EntityExchangeResult<JsonNode> fromTheDevice = login(PASSWORD, deviceToken);

        // then: in, and the device keeps the token it has
        assertThat(fromTheDevice.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(fromTheDevice.getResponseBody().path("access_token").asString()).isNotBlank();
        assertThat(fromTheDevice.getResponseBody().has("device_token")).isFalse();
    }

    @Test
    void shouldLockOnlyTheDeviceAfterItsOwnFailures() {
        // given a device that fails 5 times
        String deviceToken = login(PASSWORD, null).getResponseBody().path("device_token").asString();
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            assertThat(login("wrong-password", deviceToken).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        // when / then: the device is locked, even for the right password; the e-mail is not
        assertThat(login(PASSWORD, deviceToken).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(login(PASSWORD, null).getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(count("login_attempts")).isZero();
    }

    @Test
    void shouldCountEveryFailureWhenManyAttemptsArriveFromTheDeviceAtTheSameMoment() throws Exception {
        // given
        String deviceToken = login(PASSWORD, null).getResponseBody().path("device_token").asString();

        // when: 12 wrong passwords at once, from the device
        List<Object> results = Simultaneously.run(12, i -> () -> loginUseCase.execute(
                new LoginCommand(EMAIL, "wrong-" + i, deviceToken)));

        // then: the lock of the device row makes them take turns, so exactly 5 are checked
        assertThat(results).filteredOn(InvalidCredentialsException.class::isInstance)
                .hasSize(LoginAttempts.MAX_FAILURES);
        assertThat(results).filteredOn(TooManyLoginAttemptsException.class::isInstance)
                .hasSize(12 - LoginAttempts.MAX_FAILURES);
        assertThatThrownBy(() -> loginUseCase.execute(new LoginCommand(EMAIL, PASSWORD, deviceToken)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void shouldNotTrustTheDeviceOfAnotherCustomer() {
        // given the device of another customer, and the e-mail of Maria locked
        String othersDevice = deviceOfAnotherCustomer();
        lockTheEmail();

        // when / then: like a login without a device
        assertThat(login(PASSWORD, othersDevice).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldKeepOnlyAHashOfTheDeviceToken() throws Exception {
        // given
        String deviceToken = login(PASSWORD, null).getResponseBody().path("device_token").asString();

        // when
        String stored = jdbcTemplate.queryForObject("SELECT token_hash FROM trusted_devices", String.class);

        // then
        assertThat(stored).isEqualTo(HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(deviceToken.getBytes(StandardCharsets.UTF_8))));
        assertThat(stored).doesNotContain(deviceToken);
    }

    @Test
    void shouldForgetTheDevicesWhenThePasswordChanges() {
        // given a device, and a password change
        JsonNode first = login(PASSWORD, null).getResponseBody();
        String deviceToken = first.path("device_token").asString();
        Map<String, String> change = Map.of("current_password", PASSWORD, "new_password", "a-brand-new-password");
        assertThat(clientWithToken(first.path("access_token").asString()).put().uri("/auth/password").body(change)
                .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        // when someone locks the e-mail
        lockTheEmail();

        // then: the old device is not trusted any more
        assertThat(count("trusted_devices")).isZero();
        assertThat(login("a-brand-new-password", deviceToken).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldDeleteTheForgottenDevicesInTheCleanup() {
        // given one device forgotten and one still trusted
        login(PASSWORD, null);
        login(PASSWORD, null);
        jdbcTemplate.update("UPDATE trusted_devices SET created_at = ?, expires_at = ? WHERE id = "
                        + "(SELECT id FROM trusted_devices ORDER BY id LIMIT 1)",
                LocalDateTime.now().minusDays(91), LocalDateTime.now().minusDays(1));

        // when
        cleanupJobLauncher.launch(LocalDate.now());

        // then
        assertThat(count("trusted_devices")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM trusted_devices WHERE expires_at > now()", Integer.class)).isEqualTo(1);
    }

    private void lockTheEmail() {
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            login("wrong-password", null);
        }
    }

    private String deviceOfAnotherCustomer() {
        Map<String, Object> other = Map.of(
                "name", "Joao Pereira", "email", "joao.pereira@example.com", "document", "11144477735",
                "phone", "11912345678", "birth_date", "1985-03-20", "password", PASSWORD);
        assertThat(http.post().uri("/customers").body(other).exchange().returnResult(String.class).getStatus())
                .isEqualTo(HttpStatus.CREATED);
        return http.post().uri("/auth/login").body(Map.of("email", "joao.pereira@example.com", "password", PASSWORD))
                .exchange().returnResult(JsonNode.class).getResponseBody().path("device_token").asString();
    }

    private EntityExchangeResult<JsonNode> login(String password, String deviceToken) {
        Map<String, String> body = new HashMap<>();
        body.put("email", EMAIL);
        body.put("password", password);
        if (deviceToken != null) {
            body.put("device_token", deviceToken);
        }
        return http.post().uri("/auth/login").body(body).exchange().returnResult(JsonNode.class);
    }
}
