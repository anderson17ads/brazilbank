package br.com.anderson17ads.brazilbank.domain.credential;

import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptsTest {

    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final LocalDateTime NOW = LocalDateTime.of(2025, 9, 30, 10, 0, 0);

    @Test
    void shouldNotBeLockedWithoutFailures() {
        // given
        LoginAttempts attempts = LoginAttempts.none(EMAIL);

        // when / then
        assertThat(attempts.isLockedAt(NOW)).isFalse();
        assertThat(attempts.remainingLockAt(NOW)).isEqualTo(Duration.ZERO);
    }

    @Test
    void shouldNotLockBeforeTheLimit() {
        // given
        LoginAttempts attempts = LoginAttempts.none(EMAIL);

        // when
        failTimes(attempts, LoginAttempts.MAX_FAILURES - 1, NOW);

        // then
        assertThat(attempts.isLockedAt(NOW)).isFalse();
        assertThat(attempts.getFailedCount()).isEqualTo(LoginAttempts.MAX_FAILURES - 1);
    }

    @Test
    void shouldLockForFifteenMinutesWhenReachingTheLimit() {
        // given
        LoginAttempts attempts = LoginAttempts.none(EMAIL);

        // when
        failTimes(attempts, LoginAttempts.MAX_FAILURES, NOW);

        // then
        assertThat(attempts.isLockedAt(NOW)).isTrue();
        assertThat(attempts.remainingLockAt(NOW)).isEqualTo(Duration.ofMinutes(15));
        assertThat(attempts.isLockedAt(NOW.plusMinutes(14))).isTrue();
        assertThat(attempts.isLockedAt(NOW.plusMinutes(15))).isFalse();
    }

    @Test
    void shouldStartCountingAgainWhenTheLockEnds() {
        // given
        LoginAttempts attempts = LoginAttempts.none(EMAIL);
        failTimes(attempts, LoginAttempts.MAX_FAILURES, NOW);
        LocalDateTime afterLock = NOW.plusMinutes(16);

        // when
        attempts.registerFailureAt(afterLock);

        // then
        assertThat(attempts.isLockedAt(afterLock)).isFalse();
        assertThat(attempts.getFailedCount()).isEqualTo(1);
    }

    @Test
    void shouldForgetFailuresOlderThanTheWindow() {
        // given: 4 failures, then a long pause
        LoginAttempts attempts = LoginAttempts.none(EMAIL);
        failTimes(attempts, LoginAttempts.MAX_FAILURES - 1, NOW);
        LocalDateTime later = NOW.plus(LoginAttempts.FAILURE_WINDOW);

        // when
        attempts.registerFailureAt(later);

        // then: the 5th failure counts as the 1st of a new window
        assertThat(attempts.isLockedAt(later)).isFalse();
        assertThat(attempts.getFailedCount()).isEqualTo(1);
        assertThat(attempts.getFirstFailureAt()).isEqualTo(later);
    }

    @Test
    void shouldBeInactiveWithoutFailuresNorLock() {
        assertThat(LoginAttempts.none(EMAIL).isInactiveAt(NOW)).isTrue();
    }

    @Test
    void shouldBeActiveWhileCountingFailuresAndInactiveWhenTheWindowEnds() {
        LoginAttempts attempts = LoginAttempts.none(EMAIL);
        attempts.registerFailureAt(NOW);

        assertThat(attempts.isInactiveAt(NOW.plusMinutes(14))).isFalse();
        assertThat(attempts.isInactiveAt(NOW.plusMinutes(15))).isTrue();
    }

    @Test
    void shouldBeActiveWhileLockedAndInactiveWhenTheLockEnds() {
        LoginAttempts attempts = new LoginAttempts(EMAIL, 0, null, NOW.plusMinutes(10));

        assertThat(attempts.isInactiveAt(NOW)).isFalse();
        assertThat(attempts.isInactiveAt(NOW.plusMinutes(10))).isTrue();
    }

    private static void failTimes(LoginAttempts attempts, int times, LocalDateTime at) {
        for (int i = 0; i < times; i++) {
            attempts.registerFailureAt(at);
        }
    }
}
