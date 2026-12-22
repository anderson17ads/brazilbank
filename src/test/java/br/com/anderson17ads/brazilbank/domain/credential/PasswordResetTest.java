package br.com.anderson17ads.brazilbank.domain.credential;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordResetTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    @Test
    void shouldWorkFor15MinutesWhenRequested() {
        // when
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, "hash", NOW);

        // then
        assertThat(reset.getExpiresAt()).isEqualTo(NOW.plusMinutes(15));
        assertThat(reset.isUsableAt(NOW.plusMinutes(14).plusSeconds(59))).isTrue();
        assertThat(reset.isUsableAt(NOW.plusMinutes(15))).isFalse();
        assertThat(reset.getFailedAttempts()).isZero();
        assertThat(reset.getUsedAt()).isNull();
    }

    @Test
    void shouldStopWorkingWhenWrongCodesReachTheLimit() {
        // given
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, "hash", NOW);

        // when
        for (int i = 0; i < PasswordReset.MAX_FAILED_ATTEMPTS - 1; i++) {
            reset.registerFailure();
        }

        // then: the fifth wrong code ends it, so the right one does not work after it
        assertThat(reset.isUsableAt(NOW)).isTrue();
        reset.registerFailure();
        assertThat(reset.isUsableAt(NOW)).isFalse();
    }

    @Test
    void shouldWorkOnlyOnceWhenUsed() {
        // given
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, "hash", NOW);

        // when
        reset.markUsedAt(NOW.plusMinutes(1));

        // then
        assertThat(reset.getUsedAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(reset.isUsableAt(NOW.plusMinutes(2))).isFalse();
        assertThatThrownBy(() -> reset.markUsedAt(NOW.plusMinutes(2))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRefuseToBeUsedWhenExpired() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, "hash", NOW);

        assertThatThrownBy(() -> reset.markUsedAt(NOW.plusMinutes(15))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldBeReplacedOnlyAfterAMinuteWhenANewCodeIsAsked() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, "hash", NOW);

        assertThat(reset.canBeReplacedAt(NOW.plusSeconds(59))).isFalse();
        assertThat(reset.canBeReplacedAt(NOW.plusMinutes(1))).isTrue();
    }

    @Test
    void shouldRequireTheCustomerAndTheHashWhenRequested() {
        assertThatThrownBy(() -> PasswordReset.request(null, "hash", NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> PasswordReset.request(CUSTOMER_ID, null, NOW))
                .isInstanceOf(NullPointerException.class);
    }
}
