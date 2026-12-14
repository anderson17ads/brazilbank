package br.com.anderson17ads.brazilbank.application.usecase.account.deposit;

import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepositAccountUseCaseAdapterTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private boolean ranInsideUnitOfWork;

    private DepositAccountUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };

        useCase = new DepositAccountUseCaseAdapter(
                accountRepository,
                transactionRepository,
                new TransactionFactory(),
                unitOfWork
        );
    }

    @Test
    void shouldUpdateBalanceAndRecordTransactionWhenDepositIsValid() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.of(accountWithBalance("100.00")));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Transaction result = useCase.execute(new DepositAccountCommand(ACCOUNT_ID, new BigDecimal("50.00")));

        // then
        ArgumentCaptor<Account> savedAccount = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(savedAccount.capture());
        assertThat(savedAccount.getValue().getBalance()).isEqualTo(Money.of("150.00"));

        assertThat(result.getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(result.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(result.getAmount()).isEqualTo(Money.of("50.00"));
        assertThat(result.getBalanceAfter()).isEqualTo(Money.of("150.00"));

        assertThat(ranInsideUnitOfWork).isTrue();
    }

    @Test
    void shouldNotSaveAnythingWhenAccountDoesNotExist() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new DepositAccountCommand(ACCOUNT_ID, new BigDecimal("50.00"))))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage(String.format("Account %s not found", ACCOUNT_ID));

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveAnythingWhenAmountIsInvalid() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.of(accountWithBalance("100.00")));

        // when / then
        assertThatThrownBy(() -> useCase.execute(new DepositAccountCommand(ACCOUNT_ID, new BigDecimal("-1.00"))))
                .isInstanceOf(InvalidAmountException.class);

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void shouldNotLockAccountWhenAmountHasMoreThanTwoDecimalPlaces() {
        // when / then
        assertThatThrownBy(() -> useCase.execute(new DepositAccountCommand(ACCOUNT_ID, new BigDecimal("10.001"))))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Amount must have at most 2 decimal places");

        verify(accountRepository, never()).findByIdWithLock(any());
        assertThat(ranInsideUnitOfWork).isFalse();
    }

    private static Account accountWithBalance(String balance) {
        return new Account(
                ACCOUNT_ID, AccountNumber.restore("3332ba32-a"), Money.of(balance), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );
    }
}
