package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SavingsYieldPolicyTest {

    private final SavingsYieldPolicy policy = new SavingsYieldPolicy(new BigDecimal("0.0001663"));

    @ParameterizedTest
    @CsvSource({
            "1000.00, 0.16",       // 0.1663: the fraction of a cent is dropped
            "999.99, 0.16",        // 0.16629...
            "100000.00, 16.63",
            "60.13, 0.00",         // 0.0099...: rounding up would pay a cent that was not earned
            "60.14, 0.01",
            "0.00, 0.00"
    })
    void shouldDropFractionsOfACentWhenCalculatingTheYield(String balance, String expectedYield) {
        assertThat(policy.calculate(Money.of(balance))).isEqualTo(Money.of(expectedYield));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.0001", "1", "1.5"})
    void shouldRejectRateWhenItIsNotBetweenZeroAndOne(String rate) {
        assertThatThrownBy(() -> new SavingsYieldPolicy(new BigDecimal(rate)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
