package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAccountException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAmountException;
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
        assertThat(account.getCreatedAt()).isNotNull();
        assertThat(account.getUpdatedAt()).isNull();
        assertThat(account.getDeletedAt()).isNull();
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

    @Test
    void shouldIncreaseBalanceAndSetUpdatedAtWhenDepositing() {
        // given
        Account account = new Account(NUMBER, new BigDecimal("100.00"), CUSTOMER_ID, TYPE);

        // when
        account.deposit(new BigDecimal("50.25"));

        // then
        assertThat(account.getBalance()).isEqualByComparingTo("150.25");
        assertThat(account.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldAcceptDepositWhenAmountHasNoDecimalPlaces() {
        Account account = new Account(NUMBER, BigDecimal.ZERO, CUSTOMER_ID, TYPE);

        account.deposit(new BigDecimal("100"));

        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void shouldAcceptDepositWhenAmountIsTheSmallestPossible() {
        Account account = new Account(NUMBER, BigDecimal.ZERO, CUSTOMER_ID, TYPE);

        account.deposit(new BigDecimal("0.01"));

        assertThat(account.getBalance()).isEqualByComparingTo("0.01");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsZero() {
        assertDepositRejected(BigDecimal.ZERO, "Deposit amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsNegative() {
        assertDepositRejected(new BigDecimal("-10.00"), "Deposit amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsMissing() {
        assertDepositRejected(null, "Deposit amount is required");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountHasMoreThanTwoDecimalPlaces() {
        assertDepositRejected(new BigDecimal("10.001"), "Deposit amount must have at most 2 decimal places");
    }

    private static void assertDepositRejected(BigDecimal amount, String expectedMessage) {
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        assertThatThrownBy(() -> account.deposit(amount))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage(expectedMessage);

        assertThat(account.getBalance()).isEqualByComparingTo(BALANCE);
        assertThat(account.getUpdatedAt()).isNull();
    }

    @Test
    void shouldDecreaseBalanceAndSetUpdatedAtWhenWithdrawing() {
        // given
        Account account = new Account(NUMBER, new BigDecimal("100.00"), CUSTOMER_ID, TYPE);

        // when
        account.withdraw(new BigDecimal("30.50"));

        // then
        assertThat(account.getBalance()).isEqualByComparingTo("69.50");
        assertThat(account.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldLeaveZeroBalanceWhenWithdrawingTheWholeBalance() {
        Account account = new Account(NUMBER, new BigDecimal("100.00"), CUSTOMER_ID, TYPE);

        account.withdraw(new BigDecimal("100.00"));

        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalIsGreaterThanBalance() {
        // given
        Account account = new Account(NUMBER, new BigDecimal("100.00"), CUSTOMER_ID, TYPE);

        // when / then
        assertThatThrownBy(() -> account.withdraw(new BigDecimal("100.01")))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("requested 100.01, available 100.00");

        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
        assertThat(account.getUpdatedAt()).isNull();
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsZero() {
        assertWithdrawalRejected(BigDecimal.ZERO, "Withdrawal amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsNegative() {
        assertWithdrawalRejected(new BigDecimal("-10.00"), "Withdrawal amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsMissing() {
        assertWithdrawalRejected(null, "Withdrawal amount is required");
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountHasMoreThanTwoDecimalPlaces() {
        assertWithdrawalRejected(new BigDecimal("10.001"), "Withdrawal amount must have at most 2 decimal places");
    }

    private static void assertWithdrawalRejected(BigDecimal amount, String expectedMessage) {
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        assertThatThrownBy(() -> account.withdraw(amount))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage(expectedMessage);

        assertThat(account.getBalance()).isEqualByComparingTo(BALANCE);
    }

    @Test
    void shouldMarkClosedWhenClosingAccountWithZeroBalance() {
        // given
        Account account = new Account(NUMBER, new BigDecimal("0.00"), CUSTOMER_ID, TYPE);

        // when
        account.close();

        // then
        assertThat(account.isClosed()).isTrue();
        assertThat(account.getDeletedAt()).isNotNull();
        assertThat(account.getUpdatedAt()).isEqualTo(account.getDeletedAt());
    }

    @Test
    void shouldThrowExceptionWhenClosingAccountWithBalance() {
        // given
        Account account = new Account(NUMBER, new BigDecimal("0.01"), CUSTOMER_ID, TYPE);

        // when / then
        assertThatThrownBy(account::close)
                .isInstanceOf(AccountHasBalanceException.class)
                .hasMessageContaining("cannot be closed with balance 0.01");

        assertThat(account.isClosed()).isFalse();
    }

    @Test
    void shouldThrowExceptionWhenClosingAnAlreadyClosedAccount() {
        Account account = closedAccount();

        assertThatThrownBy(account::close).isInstanceOf(AccountClosedException.class);
    }

    @Test
    void shouldRejectDepositWhenAccountIsClosed() {
        Account account = closedAccount();

        assertThatThrownBy(() -> account.deposit(new BigDecimal("10.00"))).isInstanceOf(AccountClosedException.class);
        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void shouldRejectWithdrawalWhenAccountIsClosed() {
        Account account = closedAccount();

        assertThatThrownBy(() -> account.withdraw(new BigDecimal("10.00"))).isInstanceOf(AccountClosedException.class);
    }

    private static Account closedAccount() {
        Account account = new Account(NUMBER, BigDecimal.ZERO, CUSTOMER_ID, TYPE);
        account.close();
        return account;
    }
}
