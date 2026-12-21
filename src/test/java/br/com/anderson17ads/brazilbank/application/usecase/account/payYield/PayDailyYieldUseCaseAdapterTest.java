package br.com.anderson17ads.brazilbank.application.usecase.account.payYield;

import br.com.anderson17ads.brazilbank.application.command.account.PayDailyYieldCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.SavingsYieldPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import br.com.anderson17ads.brazilbank.domain.transaction.policy.EndOfDayBalancePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayDailyYieldUseCaseAdapterTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final LocalDate YIELD_DATE = LocalDate.of(2026, 12, 17);
    private static final LocalDateTime BEFORE_THE_DAY = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
    private static final PayDailyYieldCommand COMMAND = new PayDailyYieldCommand(ACCOUNT_ID, YIELD_DATE);

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private boolean ranInsideUnitOfWork;

    private PayDailyYieldUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };

        useCase = new PayDailyYieldUseCaseAdapter(
                accountRepository,
                transactionRepository,
                new TransactionFactory(),
                new SavingsYieldPolicy(new BigDecimal("0.0001663")),
                new EndOfDayBalancePolicy(),
                unitOfWork
        );
    }

    @Test
    void shouldAddYieldToBalanceAndRecordItWithItsDayWhenAccountEarns() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID))
                .thenReturn(Optional.of(account(AccountType.SAVINGS, "1000.00", BEFORE_THE_DAY)));
        when(transactionRepository.existsYieldByAccountIdAndYieldDate(ACCOUNT_ID, YIELD_DATE)).thenReturn(false);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Optional<Transaction> result = useCase.execute(COMMAND);

        // then
        assertThat(ranInsideUnitOfWork).isTrue();
        assertThat(result).isPresent();
        assertThat(result.get().getType()).isEqualTo(TransactionType.YIELD);
        assertThat(result.get().getAmount()).isEqualTo(Money.of("0.16"));
        assertThat(result.get().getBalanceAfter()).isEqualTo(Money.of("1000.16"));
        assertThat(result.get().getYieldDate()).isEqualTo(YIELD_DATE);

        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        InOrder order = inOrder(accountRepository, transactionRepository);
        order.verify(accountRepository).findByIdWithLock(ACCOUNT_ID);
        order.verify(transactionRepository).existsYieldByAccountIdAndYieldDate(ACCOUNT_ID, YIELD_DATE);
        order.verify(accountRepository).save(saved.capture());
        assertThat(saved.getValue().getBalance()).isEqualTo(Money.of("1000.16"));
    }

    @Test
    void shouldEarnOnTheBalanceAtTheEndOfTheDayWhenMoneyCameInAfterIt() {
        // given: 1000.00 at the end of the day, and a deposit of 500.00 the next morning, before the job ran
        when(accountRepository.findByIdWithLock(ACCOUNT_ID))
                .thenReturn(Optional.of(account(AccountType.SAVINGS, "1500.00", BEFORE_THE_DAY)));
        LocalDateTime endOfTheDay = YIELD_DATE.plusDays(1).atStartOfDay();
        when(transactionRepository.findByAccountIdMadeSince(ACCOUNT_ID, endOfTheDay)).thenReturn(List.of(
                new Transaction(UUID.randomUUID(), ACCOUNT_ID, TransactionType.DEPOSIT, Money.of("500.00"),
                        Money.of("1500.00"), endOfTheDay.plusHours(1), null, UUID.randomUUID(), null)
        ));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Optional<Transaction> result = useCase.execute(COMMAND);

        // then: the yield of 1000.00, added to the balance of now
        assertThat(result).isPresent();
        assertThat(result.get().getAmount()).isEqualTo(Money.of("0.16"));
        assertThat(result.get().getBalanceAfter()).isEqualTo(Money.of("1500.16"));
    }

    @Test
    void shouldPayNothingWhenTheDayWasAlreadyPaid() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID))
                .thenReturn(Optional.of(account(AccountType.SAVINGS, "1000.00", BEFORE_THE_DAY)));
        when(transactionRepository.existsYieldByAccountIdAndYieldDate(ACCOUNT_ID, YIELD_DATE)).thenReturn(true);

        // when / then
        assertThat(useCase.execute(COMMAND)).isEmpty();
        verifyNothingPaid();
    }

    @Test
    void shouldPayNothingWhenAccountDoesNotEarnYield() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID))
                .thenReturn(Optional.of(account(AccountType.CHECKING, "1000.00", BEFORE_THE_DAY)));

        // when / then
        assertThat(useCase.execute(COMMAND)).isEmpty();
        verifyNothingPaid();
    }

    @Test
    void shouldPayNothingWhenAccountWasOpenedAfterTheDay() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.of(
                account(AccountType.SAVINGS, "1000.00", YIELD_DATE.plusDays(1).atStartOfDay())
        ));

        // when / then
        assertThat(useCase.execute(COMMAND)).isEmpty();
        verifyNothingPaid();
    }

    @Test
    void shouldPayNothingWhenBalanceIsTooSmallToEarnACent() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID))
                .thenReturn(Optional.of(account(AccountType.SAVINGS, "10.00", BEFORE_THE_DAY)));
        when(transactionRepository.existsYieldByAccountIdAndYieldDate(ACCOUNT_ID, YIELD_DATE)).thenReturn(false);

        // when / then
        assertThat(useCase.execute(COMMAND)).isEmpty();
        verifyNothingPaid();
    }

    @Test
    void shouldThrowExceptionWhenAccountDoesNotExist() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND)).isInstanceOf(AccountNotFoundException.class);
        verifyNothingPaid();
    }

    private void verifyNothingPaid() {
        verify(accountRepository, never()).save(any(Account.class));
        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    private static Account account(AccountType type, String balance, LocalDateTime createdAt) {
        return new Account(
                ACCOUNT_ID, AccountNumber.restore("3332ba32-a"), Money.of(balance), UUID.randomUUID(),
                type, createdAt, null, null, 0L
        );
    }
}
