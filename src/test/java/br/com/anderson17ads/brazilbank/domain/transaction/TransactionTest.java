package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionTest {

    private static final UUID KEY = UUID.randomUUID();
    private static final Transaction DEPOSIT = new Transaction(
            UUID.randomUUID(), UUID.randomUUID(), TransactionType.DEPOSIT,
            Money.of("10.00"), Money.of("110.00"), LocalDateTime.now(), null, KEY, null
    );

    @Test
    void shouldAcceptRepeatedRequestWhenTypeAndAmountMatch() {
        assertThatCode(() -> DEPOSIT.requireSameMovement(TransactionType.DEPOSIT, Money.of("10")))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldThrowExceptionWhenAmountIsDifferent() {
        assertThatThrownBy(() -> DEPOSIT.requireSameMovement(TransactionType.DEPOSIT, Money.of("10.01")))
                .isInstanceOf(IdempotencyKeyReusedException.class)
                .hasMessage(String.format("Idempotency key %s was already used for a different operation", KEY));
    }

    @Test
    void shouldThrowExceptionWhenTypeIsDifferent() {
        assertThatThrownBy(() -> DEPOSIT.requireSameMovement(TransactionType.WITHDRAWAL, Money.of("10.00")))
                .isInstanceOf(IdempotencyKeyReusedException.class);
    }

    @Test
    void shouldCountForTheDayItWasMadeWhenItIsNotAYield() {
        // given
        Transaction withdrawal = new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), TransactionType.WITHDRAWAL,
                Money.of("10.00"), Money.of("90.00"), LocalDateTime.of(2026, 12, 18, 23, 59, 59), null, KEY, null
        );

        // when / then
        assertThat(withdrawal.getValueDate()).isEqualTo(LocalDate.of(2026, 12, 18));
    }

    @Test
    void shouldCountForTheDayItRefersToWhenItIsAYieldPaidLate() {
        // given: the yield of the 17th, paid only on the 19th
        Transaction yield = new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), TransactionType.YIELD, Money.of("0.16"), Money.of("1000.16"),
                LocalDateTime.of(2026, 12, 19, 10, 0), null, null, LocalDate.of(2026, 12, 17)
        );

        // when / then
        assertThat(yield.getValueDate()).isEqualTo(LocalDate.of(2026, 12, 17));
    }
}
