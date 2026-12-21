package br.com.anderson17ads.brazilbank.domain.transaction.policy;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EndOfDayBalancePolicyTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 17);
    private static final LocalDateTime NEXT_MORNING = LocalDateTime.of(2026, 12, 18, 9, 0);

    private final EndOfDayBalancePolicy policy = new EndOfDayBalancePolicy();

    @Test
    void shouldBeTheCurrentBalanceWhenNothingMovedAfterTheDay() {
        // when
        Money balance = policy.calculate(Money.of("1000.00"), DAY, List.of());

        // then
        assertThat(balance).isEqualTo(Money.of("1000.00"));
    }

    @Test
    void shouldTakeBackTheMoneyThatCameInAfterTheDay() {
        // given: 1000.00 at the end of the day, then a deposit, a transfer received and a yield of the next day
        List<Transaction> afterTheDay = List.of(
                movement(TransactionType.DEPOSIT, "500.00", NEXT_MORNING),
                movement(TransactionType.TRANSFER_IN, "20.00", NEXT_MORNING),
                yieldOf("0.25", DAY.plusDays(1), NEXT_MORNING.plusDays(1))
        );

        // when
        Money balance = policy.calculate(Money.of("1520.25"), DAY, afterTheDay);

        // then
        assertThat(balance).isEqualTo(Money.of("1000.00"));
    }

    @Test
    void shouldPutBackTheMoneyThatLeftAfterTheDay() {
        // given: 1000.00 at the end of the day, then a withdrawal and a transfer sent
        List<Transaction> afterTheDay = List.of(
                movement(TransactionType.WITHDRAWAL, "300.00", NEXT_MORNING),
                movement(TransactionType.TRANSFER_OUT, "700.00", NEXT_MORNING)
        );

        // when
        Money balance = policy.calculate(Money.ZERO, DAY, afterTheDay);

        // then
        assertThat(balance).isEqualTo(Money.of("1000.00"));
    }

    @Test
    void shouldKeepAYieldOfTheDayBeforePaidOnlyAfterTheDay() {
        // given: the yield of the day before was paid late, together with this one, the next morning
        List<Transaction> afterTheDay = List.of(yieldOf("0.16", DAY.minusDays(1), NEXT_MORNING));

        // when
        Money balance = policy.calculate(Money.of("1000.16"), DAY, afterTheDay);

        // then it counts for its own day, so this day earns on it too
        assertThat(balance).isEqualTo(Money.of("1000.16"));
    }

    private static Transaction movement(TransactionType type, String amount, LocalDateTime createdAt) {
        return new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), type, Money.of(amount), Money.ZERO, createdAt, null, null, null
        );
    }

    private static Transaction yieldOf(String amount, LocalDate yieldDate, LocalDateTime createdAt) {
        return new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), TransactionType.YIELD, Money.of(amount), Money.ZERO,
                createdAt, null, null, yieldDate
        );
    }
}
