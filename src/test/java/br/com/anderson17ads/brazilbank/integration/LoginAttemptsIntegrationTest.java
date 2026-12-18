package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Password guessing: after 5 failures in 15 minutes, the e-mail is locked for 15 minutes.
 */
class LoginAttemptsIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";
    private static final String UNKNOWN_EMAIL = "nobody@example.com";

    @Autowired
    private LoginUseCase loginUseCase;

    @Autowired
    private TestRestTemplate http;

    @BeforeEach
    void setUp() {
        givenCustomer();
    }

    @Test
    void shouldLockTheEmailEvenForTheRightPasswordAfterTooManyFailures() {
        // given
        failTimes(EMAIL, LoginAttempts.MAX_FAILURES);

        // when
        ResponseEntity<String> response = login(EMAIL, PASSWORD);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        long retryAfter = Long.parseLong(response.getHeaders().getFirst("Retry-After"));
        assertThat(retryAfter).isBetween(1L, LoginAttempts.LOCK_DURATION.getSeconds());
    }

    @Test
    void shouldLockAnUnknownEmailTheSameWaySoTheLockRevealsNothing() {
        // given
        failTimes(UNKNOWN_EMAIL, LoginAttempts.MAX_FAILURES);

        // when
        ResponseEntity<String> response = login(UNKNOWN_EMAIL, PASSWORD);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldForgetTheFailuresAfterASuccessfulLogin() {
        // given
        failTimes(EMAIL, LoginAttempts.MAX_FAILURES - 1);
        assertThat(login(EMAIL, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);

        // when
        failTimes(EMAIL, LoginAttempts.MAX_FAILURES - 1);

        // then
        assertThat(login(EMAIL, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldLetTheCustomerInAgainWhenTheLockEnds() {
        // given
        failTimes(EMAIL, LoginAttempts.MAX_FAILURES);
        jdbcTemplate.update("UPDATE login_attempts SET locked_until = ?", LocalDateTime.now().minusSeconds(1));

        // when / then
        assertThat(login(EMAIL, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldCountEveryFailureWhenManyAttemptsArriveAtTheSameMoment() throws Exception {
        // when: 12 wrong passwords at once
        List<Object> results = Simultaneously.run(12, i -> () -> loginUseCase.execute(new LoginCommand(EMAIL, "wrong-" + i)));

        // then: the row lock makes them take turns, so exactly 5 are checked and the others find the e-mail locked
        assertThat(results).filteredOn(InvalidCredentialsException.class::isInstance).hasSize(LoginAttempts.MAX_FAILURES);
        assertThat(results).filteredOn(TooManyLoginAttemptsException.class::isInstance).hasSize(12 - LoginAttempts.MAX_FAILURES);
        assertThatThrownBy(() -> loginUseCase.execute(new LoginCommand(EMAIL, PASSWORD)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void shouldStoreAHashOfTheEmailNeverTheEmailItself() {
        // given
        failTimes("Maria.Silva@Example.com", 1);

        // when
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT email_hash, failed_count FROM login_attempts");

        // then: the hash is of the normalized e-mail, so upper and lower case share the same count
        assertThat((String) row.get("email_hash")).hasSize(64).doesNotContain("maria");
        failTimes(EMAIL, 1);
        assertThat(jdbcTemplate.queryForObject("SELECT failed_count FROM login_attempts", Integer.class)).isEqualTo(2);
    }

    private void failTimes(String email, int times) {
        for (int i = 0; i < times; i++) {
            assertThat(login(email, "wrong-password").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    private ResponseEntity<String> login(String email, String password) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        return http.postForEntity("/auth/login", body, String.class);
    }
}
