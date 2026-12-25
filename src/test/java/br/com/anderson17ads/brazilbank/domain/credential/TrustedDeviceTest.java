package br.com.anderson17ads.brazilbank.domain.credential;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrustedDeviceTest {
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Duration REMEMBER_FOR = Duration.ofDays(90);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 10, 0);

    @Test
    void shouldBeTrustedForItsCustomerUntilItIsForgotten() {
        // given
        TrustedDevice device = TrustedDevice.trust(CUSTOMER_ID, "hash", NOW, REMEMBER_FOR);

        // then
        assertThat(device.isTrustedFor(CUSTOMER_ID, NOW.plus(REMEMBER_FOR).minusSeconds(1))).isTrue();
        assertThat(device.isTrustedFor(CUSTOMER_ID, NOW.plus(REMEMBER_FOR))).isFalse();
    }

    @Test
    void shouldNotBeTrustedForAnotherCustomer() {
        // given
        TrustedDevice device = TrustedDevice.trust(CUSTOMER_ID, "hash", NOW, REMEMBER_FOR);

        // then
        assertThat(device.isTrustedFor(UUID.randomUUID(), NOW)).isFalse();
    }

    @Test
    void shouldLockAfterTooManyFailuresOfItsOwn() {
        // given
        TrustedDevice device = TrustedDevice.trust(CUSTOMER_ID, "hash", NOW, REMEMBER_FOR);

        // when
        for (int i = 0; i < LoginFailures.MAX_FAILURES; i++) {
            device.registerFailureAt(NOW);
        }

        // then
        assertThat(device.isLockedAt(NOW)).isTrue();
        assertThat(device.remainingLockAt(NOW)).isEqualTo(LoginFailures.LOCK_DURATION);
    }

    @Test
    void shouldForgetTheFailuresAndBeRememberedForLongerAfterALogin() {
        // given a device with failures, logged in later
        TrustedDevice device = TrustedDevice.trust(CUSTOMER_ID, "hash", NOW, REMEMBER_FOR);
        device.registerFailureAt(NOW);
        LocalDateTime later = NOW.plusDays(60);

        // when
        device.loggedInAt(later, REMEMBER_FOR);

        // then
        assertThat(device.getFailures().getFailedCount()).isZero();
        assertThat(device.getExpiresAt()).isEqualTo(later.plus(REMEMBER_FOR));
    }

    @Test
    void shouldRequireTheCustomerAndTheTokenHash() {
        assertThatThrownBy(() -> TrustedDevice.trust(null, "hash", NOW, REMEMBER_FOR))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TrustedDevice.trust(CUSTOMER_ID, null, NOW, REMEMBER_FOR))
                .isInstanceOf(NullPointerException.class);
    }
}
