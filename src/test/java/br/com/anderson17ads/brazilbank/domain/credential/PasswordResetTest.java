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
    void shouldHaveNoCodeAndBeDueForDeliveryWhenRequested() {
        // when
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        // then: nothing to type until the e-mail with the code is sent
        assertThat(reset.getCodeHash()).isNull();
        assertThat(reset.isUsableAt(NOW)).isFalse();
        assertThat(reset.isDueForDeliveryAt(NOW)).isTrue();
        assertThat(reset.getDeliveryAttempts()).isZero();
        assertThat(reset.getDeliveredAt()).isNull();
    }

    @Test
    void shouldWorkFor15MinutesFromTheMomentTheCodeIsSent() {
        // given an e-mail sent 2 minutes after the request (the mail server was slow)
        PasswordReset reset = sent(NOW.plusMinutes(2));

        // then
        assertThat(reset.getExpiresAt()).isEqualTo(NOW.plusMinutes(17));
        assertThat(reset.isUsableAt(NOW.plusMinutes(16).plusSeconds(59))).isTrue();
        assertThat(reset.isUsableAt(NOW.plusMinutes(17))).isFalse();
        assertThat(reset.getFailedAttempts()).isZero();
        assertThat(reset.getUsedAt()).isNull();
    }

    @Test
    void shouldWaitBeforeTryingAgainWhenADeliveryStarted() {
        // given
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        // when the delivery starts, and nobody hears back from it (the mail server failed, or the application stopped)
        reset.startDeliveryAt("hash", NOW);

        // then: no second try at the same time, another one after the interval
        assertThat(reset.isDueForDeliveryAt(NOW.plusSeconds(29))).isFalse();
        assertThat(reset.isDueForDeliveryAt(NOW.plusSeconds(30))).isTrue();
        assertThat(reset.getDeliveryAttempts()).isEqualTo(1);
    }

    @Test
    void shouldReplaceTheCodeWhenTriedAgain() {
        // given a first try that failed
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);
        reset.startDeliveryAt("first-hash", NOW);

        // when
        reset.startDeliveryAt("second-hash", NOW.plusSeconds(30));

        // then
        assertThat(reset.getCodeHash()).isEqualTo("second-hash");
        assertThat(reset.getDeliveryAttempts()).isEqualTo(2);
        assertThat(reset.getExpiresAt()).isEqualTo(NOW.plusSeconds(30).plus(PasswordReset.VALIDITY));
    }

    @Test
    void shouldNotBeSentAgainWhenDelivered() {
        // given
        PasswordReset reset = sent(NOW);

        // then
        assertThat(reset.getDeliveredAt()).isEqualTo(NOW);
        assertThat(reset.isDueForDeliveryAt(NOW.plusMinutes(1))).isFalse();
        assertThatThrownBy(() -> reset.startDeliveryAt("hash", NOW.plusMinutes(1)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldGiveUpTheDeliveryAfterTheDeadline() {
        // given the mail server failed at every try
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);
        reset.startDeliveryAt("hash", NOW);

        // then
        assertThat(reset.isDueForDeliveryAt(NOW.plusMinutes(14).plusSeconds(59))).isTrue();
        assertThat(reset.isDueForDeliveryAt(NOW.plus(PasswordReset.DELIVERY_DEADLINE))).isFalse();
    }

    @Test
    void shouldRefuseToBeDeliveredWithoutACode() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        assertThatThrownBy(() -> reset.markDeliveredAt(NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldKnowWhetherItIsStillTheSameRequest() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        assertThat(reset.wasRequestedAt(NOW)).isTrue();
        assertThat(reset.wasRequestedAt(NOW.minusMinutes(2))).isFalse();
    }

    @Test
    void shouldStopWorkingWhenWrongCodesReachTheLimit() {
        // given
        PasswordReset reset = sent(NOW);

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
        PasswordReset reset = sent(NOW);

        // when
        reset.markUsedAt(NOW.plusMinutes(1));

        // then
        assertThat(reset.getUsedAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(reset.isUsableAt(NOW.plusMinutes(2))).isFalse();
        assertThatThrownBy(() -> reset.markUsedAt(NOW.plusMinutes(2))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRefuseToBeUsedWhenExpired() {
        PasswordReset reset = sent(NOW);

        assertThatThrownBy(() -> reset.markUsedAt(NOW.plusMinutes(15))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldBeReplacedOnlyAfterAMinuteWhenANewCodeIsAsked() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        assertThat(reset.canBeReplacedAt(NOW.plusSeconds(59))).isFalse();
        assertThat(reset.canBeReplacedAt(NOW.plusMinutes(1))).isTrue();
    }

    @Test
    void shouldRequireTheCustomerWhenRequestedAndTheHashWhenSent() {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);

        assertThatThrownBy(() -> PasswordReset.request(null, NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> reset.startDeliveryAt(null, NOW)).isInstanceOf(NullPointerException.class);
    }

    private static PasswordReset sent(LocalDateTime at) {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, NOW);
        reset.startDeliveryAt("hash", at);
        reset.markDeliveredAt(at);
        return reset;
    }
}
