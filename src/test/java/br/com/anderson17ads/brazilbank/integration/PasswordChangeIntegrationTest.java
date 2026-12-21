package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.exception.WrongCurrentPasswordException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.http.HttpStatus;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordChangeIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";
    private static final String NEW_PASSWORD = "my-new-password-456";
    private static final String CHANGED = "changed";

    @Autowired
    private RestTestClient http;

    @Autowired
    private ChangePasswordUseCase changePasswordUseCase;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldLoginOnlyWithTheNewPasswordAfterTheChange() {
        // when
        EntityExchangeResult<String> response = changePassword(PASSWORD, NEW_PASSWORD);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(login(NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT password_hash, updated_at FROM credentials");
        assertThat((String) row.get("password_hash")).startsWith("{bcrypt}").doesNotContain(NEW_PASSWORD);
        assertThat((Timestamp) row.get("updated_at")).isNotNull();
    }

    @Test
    void shouldLockTheEmailWhenTheCurrentPasswordIsGuessedTooManyTimes() {
        // given: a stolen token is not enough to guess the password without limit
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            assertThat(changePassword("wrong-password", NEW_PASSWORD).getStatus())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        // when
        EntityExchangeResult<String> change = changePassword(PASSWORD, NEW_PASSWORD);

        // then: the same lock as the login, for both
        assertThat(change.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(change.getResponseHeaders().getFirst("Retry-After")).isNotNull();
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldKeepThePasswordWhenTheNewOneIsInvalidOrTheSame() {
        // when
        EntityExchangeResult<String> tooShort = changePassword(PASSWORD, "short");
        EntityExchangeResult<String> same = changePassword(PASSWORD, PASSWORD);

        // then
        assertThat(tooShort.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(same.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(same.getResponseBody()).contains("New password must be different from the current one");
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRequireToken() {
        // when
        EntityExchangeResult<String> response = http.put().uri("/auth/password")
                .body(body(PASSWORD, NEW_PASSWORD))
                .exchange()
                .returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldChangeOnlyOnceWhenTheSameCurrentPasswordIsUsedSimultaneously() throws Exception {
        // when: 5 changes at once, all confirming the same current password, each to a different new one
        List<Object> results = Simultaneously.run(5, i -> () -> {
            changePasswordUseCase.execute(new ChangePasswordCommand(customerId, PASSWORD, NEW_PASSWORD + i));
            return CHANGED;
        });

        // then: they take turns, and after the first one the current password is no longer valid
        assertThat(results).filteredOn(CHANGED::equals).hasSize(1);
        assertThat(results).filteredOn(WrongCurrentPasswordException.class::isInstance).hasSize(4);
        int winner = results.indexOf(CHANGED);
        assertThat(login(NEW_PASSWORD + winner).getStatus()).isEqualTo(HttpStatus.OK);
    }

    private EntityExchangeResult<String> changePassword(String current, String newPassword) {
        return loggedInAs(customerId).put().uri("/auth/password")
                .body(body(current, newPassword))
                .exchange()
                .returnResult(String.class);
    }

    private static Map<String, String> body(String current, String newPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("current_password", current);
        body.put("new_password", newPassword);
        return body;
    }

    private EntityExchangeResult<String> login(String password) {
        Map<String, String> body = new HashMap<>();
        body.put("email", EMAIL);
        body.put("password", password);
        return http.post().uri("/auth/login").body(body).exchange().returnResult(String.class);
    }
}
