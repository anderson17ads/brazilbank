package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * How much a savings account earns in one day: the balance times the daily rate.
 * Fractions of a cent are dropped (rounded down): the bank never pays money that does not exist in the balance.
 * A small balance can therefore earn zero.
 */
public class SavingsYieldPolicy {
    private final BigDecimal dailyRate;

    /**
     * @param dailyRate e.g. 0.0001663 for 0.01663% a day (about 0.5% a month)
     */
    public SavingsYieldPolicy(BigDecimal dailyRate) {
        Objects.requireNonNull(dailyRate, "Daily yield rate is required");
        if (dailyRate.signum() <= 0 || dailyRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Daily yield rate must be between 0 and 1, got " + dailyRate);
        }
        this.dailyRate = dailyRate;
    }

    public Money calculate(Money balance) {
        BigDecimal yield = balance.getAmount().multiply(dailyRate).setScale(Money.SCALE, RoundingMode.DOWN);
        return Money.of(yield);
    }
}
