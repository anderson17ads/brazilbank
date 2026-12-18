package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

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
}
