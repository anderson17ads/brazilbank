package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAccountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTest {

    private static final String NUMBER = "3332ba32-a";
    private static final BigDecimal BALANCE = new BigDecimal("500.00");
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final AccountType TYPE = AccountType.CHECKING;

    @Test
    void shouldOpenAccountWhenAllFieldsAreValid() {
        // when
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        // then
        assertThat(account.getNumber()).isEqualTo(NUMBER);
        assertThat(account.getBalance()).isEqualByComparingTo(BALANCE);
        assertThat(account.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(account.getType()).isEqualTo(TYPE);
    }

    @Test
    void shouldOpenAccountWhenInitialBalanceIsZero() {
        Account account = new Account(NUMBER, BigDecimal.ZERO, CUSTOMER_ID, TYPE);

        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void shouldThrowExceptionWhenInitialBalanceIsNegative() {
        BigDecimal negative = new BigDecimal("-0.01");

        assertThatThrownBy(() -> new Account(NUMBER, negative, CUSTOMER_ID, TYPE))
                .isInstanceOf(InvalidAccountException.class)
                .hasMessage("Account initial balance cannot be negative");
    }

    @Test
    void shouldThrowExceptionWhenInitialBalanceIsMissing() {
        assertThatThrownBy(() -> new Account(NUMBER, null, CUSTOMER_ID, TYPE))
                .isInstanceOf(InvalidAccountException.class)
                .hasMessage("Account initial balance is required");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldThrowExceptionWhenNumberIsBlank(String number) {
        assertThatThrownBy(() -> new Account(number, BALANCE, CUSTOMER_ID, TYPE))
                .isInstanceOf(InvalidAccountException.class)
                .hasMessage("Account number is required");
    }

    @Test
    void shouldThrowExceptionWhenCustomerIdIsMissing() {
        assertThatThrownBy(() -> new Account(NUMBER, BALANCE, null, TYPE))
                .isInstanceOf(InvalidAccountException.class)
                .hasMessage("Account customer id is required");
    }

    @Test
    void shouldThrowExceptionWhenTypeIsMissing() {
        assertThatThrownBy(() -> new Account(NUMBER, BALANCE, CUSTOMER_ID, null))
                .isInstanceOf(InvalidAccountException.class)
                .hasMessage("Account type is required");
    }
}
