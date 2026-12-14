package br.com.anderson17ads.brazilbank.domain.shared;

import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @ParameterizedTest
    @ValueSource(strings = {"10", "10.0", "10.00", "10.000"})
    void shouldBeEqualWhenValuesAreTheSameRegardlessOfScale(String amount) {
        // given
        Money money = Money.of(amount);

        // then
        assertThat(money).isEqualTo(Money.of("10.00"));
        assertThat(money.hashCode()).isEqualTo(Money.of("10.00").hashCode());
        assertThat(money.getAmount().scale()).isEqualTo(Money.SCALE);
        assertThat(money).hasToString("10.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.001", "0.005", "-1.999"})
    void shouldThrowExceptionWhenAmountHasMoreThanTwoDecimalPlaces(String amount) {
        assertThatThrownBy(() -> Money.of(amount))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Amount must have at most 2 decimal places");
    }

    @Test
    void shouldThrowExceptionWhenAmountIsMissing() {
        assertThatThrownBy(() -> Money.of((BigDecimal) null))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Amount is required");
    }

    @Test
    void shouldReturnNewValuesWhenAddingAndSubtracting() {
        // given
        Money hundred = Money.of("100.00");

        // when
        Money sum = hundred.add(Money.of("0.10"));
        Money difference = hundred.subtract(Money.of("100.01"));

        // then
        assertThat(sum).isEqualTo(Money.of("100.10"));
        assertThat(difference).isEqualTo(Money.of("-0.01"));
        assertThat(hundred).isEqualTo(Money.of("100.00"));
    }

    @Test
    void shouldTellTheSignOfTheAmount() {
        assertThat(Money.ZERO.isZero()).isTrue();
        assertThat(Money.of("0.01").isPositive()).isTrue();
        assertThat(Money.of("-0.01").isNegative()).isTrue();
        assertThat(Money.of("0.00").isPositive()).isFalse();
    }

    @Test
    void shouldCompareAmounts() {
        assertThat(Money.of("99.99").isLessThan(Money.of("100"))).isTrue();
        assertThat(Money.of("100").isLessThan(Money.of("100.00"))).isFalse();
    }
}
