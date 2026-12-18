package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAccountException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTest {

    private static final AccountNumber NUMBER = AccountNumber.fromSequence(1);
    private static final Money BALANCE = Money.of("500.00");
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final AccountType TYPE = AccountType.CHECKING;

    @Test
    void shouldOpenAccountWhenAllFieldsAreValid() {
        // when
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        // then
        assertThat(account.getNumber()).isEqualTo(NUMBER);
        assertThat(account.getBalance()).isEqualTo(BALANCE);
        assertThat(account.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(account.getType()).isEqualTo(TYPE);
        assertThat(account.getCreatedAt()).isNotNull();
        assertThat(account.getUpdatedAt()).isNull();
        assertThat(account.getDeletedAt()).isNull();
    }

    @Test
    void shouldOpenAccountWhenInitialBalanceIsZero() {
        Account account = new Account(NUMBER, Money.ZERO, CUSTOMER_ID, TYPE);

        assertThat(account.getBalance()).isEqualTo(Money.ZERO);
    }

    @Test
    void shouldThrowExceptionWhenInitialBalanceIsNegative() {
        Money negative = Money.of("-0.01");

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

    @Test
    void shouldThrowExceptionWhenNumberIsMissing() {
        assertThatThrownBy(() -> new Account(null, BALANCE, CUSTOMER_ID, TYPE))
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
        Account account = new Account(NUMBER, Money.of("100.00"), CUSTOMER_ID, TYPE);

        // when
        account.deposit(Money.of("50.25"));

        // then
        assertThat(account.getBalance()).isEqualTo(Money.of("150.25"));
        assertThat(account.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldAcceptDepositWhenAmountHasNoDecimalPlaces() {
        Account account = new Account(NUMBER, Money.ZERO, CUSTOMER_ID, TYPE);

        account.deposit(Money.of("100"));

        assertThat(account.getBalance()).isEqualTo(Money.of("100.00"));
    }

    @Test
    void shouldAcceptDepositWhenAmountIsTheSmallestPossible() {
        Account account = new Account(NUMBER, Money.ZERO, CUSTOMER_ID, TYPE);

        account.deposit(Money.of("0.01"));

        assertThat(account.getBalance()).isEqualTo(Money.of("0.01"));
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsZero() {
        assertDepositRejected(Money.ZERO, "Deposit amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsNegative() {
        assertDepositRejected(Money.of("-10.00"), "Deposit amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenDepositAmountIsMissing() {
        assertDepositRejected(null, "Deposit amount is required");
    }

    private static void assertDepositRejected(Money amount, String expectedMessage) {
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        assertThatThrownBy(() -> account.deposit(amount))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage(expectedMessage);

        assertThat(account.getBalance()).isEqualTo(BALANCE);
        assertThat(account.getUpdatedAt()).isNull();
    }

    @Test
    void shouldDecreaseBalanceAndSetUpdatedAtWhenWithdrawing() {
        // given
        Account account = new Account(NUMBER, Money.of("100.00"), CUSTOMER_ID, TYPE);

        // when
        account.withdraw(Money.of("30.50"));

        // then
        assertThat(account.getBalance()).isEqualTo(Money.of("69.50"));
        assertThat(account.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldLeaveZeroBalanceWhenWithdrawingTheWholeBalance() {
        Account account = new Account(NUMBER, Money.of("100.00"), CUSTOMER_ID, TYPE);

        account.withdraw(Money.of("100.00"));

        assertThat(account.getBalance()).isEqualTo(Money.ZERO);
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalIsGreaterThanBalance() {
        // given
        Account account = new Account(NUMBER, Money.of("100.00"), CUSTOMER_ID, TYPE);

        // when / then
        assertThatThrownBy(() -> account.withdraw(Money.of("100.01")))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("requested 100.01, available 100.00");

        assertThat(account.getBalance()).isEqualTo(Money.of("100.00"));
        assertThat(account.getUpdatedAt()).isNull();
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsZero() {
        assertWithdrawalRejected(Money.ZERO, "Withdrawal amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsNegative() {
        assertWithdrawalRejected(Money.of("-10.00"), "Withdrawal amount must be greater than zero");
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalAmountIsMissing() {
        assertWithdrawalRejected(null, "Withdrawal amount is required");
    }

    private static void assertWithdrawalRejected(Money amount, String expectedMessage) {
        Account account = new Account(NUMBER, BALANCE, CUSTOMER_ID, TYPE);

        assertThatThrownBy(() -> account.withdraw(amount))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage(expectedMessage);

        assertThat(account.getBalance()).isEqualTo(BALANCE);
    }

    @Test
    void shouldMarkClosedWhenClosingAccountWithZeroBalance() {
        // given
        Account account = new Account(NUMBER, Money.of("0.00"), CUSTOMER_ID, TYPE);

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
        Account account = new Account(NUMBER, Money.of("0.01"), CUSTOMER_ID, TYPE);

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

        assertThatThrownBy(() -> account.deposit(Money.of("10.00"))).isInstanceOf(AccountClosedException.class);
        assertThat(account.getBalance()).isEqualTo(Money.ZERO);
    }

    @Test
    void shouldRejectWithdrawalWhenAccountIsClosed() {
        Account account = closedAccount();

        assertThatThrownBy(() -> account.withdraw(Money.of("10.00"))).isInstanceOf(AccountClosedException.class);
    }

    private static Account closedAccount() {
        Account account = new Account(NUMBER, Money.ZERO, CUSTOMER_ID, TYPE);
        account.close();
        return account;
    }

    @Test
    void shouldEarnYieldWhenSavingsAccountIsOpenAndExistedOnTheDay() {
        Account account = accountOpenedAt(AccountType.SAVINGS, LocalDateTime.of(2026, 12, 17, 23, 59, 59), null);

        assertThat(account.earnsYieldOn(LocalDate.of(2026, 12, 17))).isTrue();
        assertThat(account.earnsYieldOn(LocalDate.of(2026, 12, 18))).isTrue();
    }

    @Test
    void shouldNotEarnYieldForDaysBeforeTheAccountWasOpened() {
        Account account = accountOpenedAt(AccountType.SAVINGS, LocalDateTime.of(2026, 12, 18, 0, 0, 0), null);

        assertThat(account.earnsYieldOn(LocalDate.of(2026, 12, 17))).isFalse();
    }

    @Test
    void shouldNotEarnYieldWhenAccountIsNotSavings() {
        Account account = accountOpenedAt(AccountType.CHECKING, LocalDateTime.of(2026, 1, 1, 10, 0, 0), null);

        assertThat(account.earnsYieldOn(LocalDate.of(2026, 12, 17))).isFalse();
    }

    @Test
    void shouldNotEarnYieldWhenAccountIsClosed() {
        Account account = accountOpenedAt(
                AccountType.SAVINGS, LocalDateTime.of(2026, 1, 1, 10, 0, 0), LocalDateTime.of(2026, 6, 1, 10, 0, 0)
        );

        assertThat(account.earnsYieldOn(LocalDate.of(2026, 12, 17))).isFalse();
    }

    private static Account accountOpenedAt(AccountType type, LocalDateTime createdAt, LocalDateTime deletedAt) {
        return new Account(
                UUID.randomUUID(), NUMBER, Money.ZERO, CUSTOMER_ID, type, createdAt, null, deletedAt, 0L
        );
    }
}
