package br.com.anderson17ads.brazilbank.domain.transfer;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.InvalidTransferException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferTest {

    private static final UUID SOURCE_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();
    private static final Money AMOUNT = Money.of("25.00");
    private static final UUID KEY = UUID.randomUUID();

    @Test
    void shouldMarkCreatedAtWhenTransferIsCreated() {
        // when
        Transfer transfer = new Transfer(SOURCE_ID, TARGET_ID, AMOUNT, KEY);

        // then
        assertThat(transfer.getId()).isNull();
        assertThat(transfer.getSourceAccountId()).isEqualTo(SOURCE_ID);
        assertThat(transfer.getTargetAccountId()).isEqualTo(TARGET_ID);
        assertThat(transfer.getAmount()).isEqualTo(AMOUNT);
        assertThat(transfer.getIdempotencyKey()).isEqualTo(KEY);
        assertThat(transfer.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldThrowExceptionWhenSourceAndTargetAreTheSameAccount() {
        assertThatThrownBy(() -> new Transfer(SOURCE_ID, SOURCE_ID, AMOUNT, KEY))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessage("Source and target accounts must be different");
    }

    @Test
    void shouldThrowExceptionWhenSourceAccountIsMissing() {
        assertThatThrownBy(() -> new Transfer(null, TARGET_ID, AMOUNT, KEY))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessage("Source account is required");
    }

    @Test
    void shouldThrowExceptionWhenTargetAccountIsMissing() {
        assertThatThrownBy(() -> new Transfer(SOURCE_ID, null, AMOUNT, KEY))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessage("Target account is required");
    }

    @Test
    void shouldThrowExceptionWhenAmountIsMissing() {
        assertThatThrownBy(() -> new Transfer(SOURCE_ID, TARGET_ID, null, KEY))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Transfer amount is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-0.01"})
    void shouldThrowExceptionWhenAmountIsNotPositive(String amount) {
        assertThatThrownBy(() -> new Transfer(SOURCE_ID, TARGET_ID, Money.of(amount), KEY))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Transfer amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenIdempotencyKeyIsMissing() {
        assertThatThrownBy(() -> new Transfer(SOURCE_ID, TARGET_ID, AMOUNT, null))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessage("Idempotency key is required");
    }

    @Test
    void shouldBeTheSameMovementOnlyWhenAccountsAndAmountMatch() {
        // given
        Transfer transfer = new Transfer(SOURCE_ID, TARGET_ID, AMOUNT, KEY);
        UUID otherId = UUID.randomUUID();

        // then
        assertThat(transfer.isSameMovementAs(new Transfer(SOURCE_ID, TARGET_ID, Money.of("25"), KEY))).isTrue();
        assertThat(transfer.isSameMovementAs(new Transfer(SOURCE_ID, TARGET_ID, Money.of("25.01"), KEY))).isFalse();
        assertThat(transfer.isSameMovementAs(new Transfer(SOURCE_ID, otherId, AMOUNT, KEY))).isFalse();
        assertThat(transfer.isSameMovementAs(new Transfer(otherId, TARGET_ID, AMOUNT, KEY))).isFalse();
    }
}
