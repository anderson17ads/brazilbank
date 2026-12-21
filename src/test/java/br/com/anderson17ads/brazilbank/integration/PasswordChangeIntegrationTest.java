package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.exception.WrongCurrentPasswordException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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
    private TestRestTemplate http;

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
        ResponseEntity<String> response = changePassword(PASSWORD, NEW_PASSWORD);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(login(NEW_PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT password_hash, updated_at FROM credentials");
        assertThat((String) row.get("password_hash")).startsWith("{bcrypt}").doesNotContain(NEW_PASSWORD);
        assertThat((Timestamp) row.get("updated_at")).isNotNull();
    }

    @Test
    void shouldLockTheEmailWhenTheCurrentPasswordIsGuessedTooManyTimes() {
        // given: a stolen token is not enough to guess the password without limit
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            assertThat(changePassword("wrong-password", NEW_PASSWORD).getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        // when
        ResponseEntity<String> change = changePassword(PASSWORD, NEW_PASSWORD);

        // then: the same lock as the login, for both
        assertThat(change.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(change.getHeaders().getFirst("Retry-After")).isNotNull();
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldKeepThePasswordWhenTheNewOneIsInvalidOrTheSame() {
        // when
        ResponseEntity<String> tooShort = changePassword(PASSWORD, "short");
        ResponseEntity<String> same = changePassword(PASSWORD, PASSWORD);

        // then
        assertThat(tooShort.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(same.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(same.getBody()).contains("New password must be different from the current one");
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRequireToken() {
        // when
        ResponseEntity<String> response = http.exchange(
                "/auth/password", HttpMethod.PUT, new HttpEntity<>(body(PASSWORD, NEW_PASSWORD)), String.class
        );

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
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
        assertThat(login(NEW_PASSWORD + winner).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> changePassword(String current, String newPassword) {
        return loggedInAs(customerId).exchange(
                "/auth/password", HttpMethod.PUT, new HttpEntity<>(body(current, newPassword)), String.class
        );
    }

    private static Map<String, String> body(String current, String newPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("current_password", current);
        body.put("new_password", newPassword);
        return body;
    }

    private ResponseEntity<String> login(String password) {
        Map<String, String> body = new HashMap<>();
        body.put("email", EMAIL);
        body.put("password", password);
        return http.postForEntity("/auth/login", body, String.class);
    }
}
