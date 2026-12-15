package br.com.anderson17ads.brazilbank.application.usecase.account.close;

import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloseAccountUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final CloseAccountCommand COMMAND = new CloseAccountCommand(CUSTOMER_ID, ACCOUNT_ID);

    @Mock
    private AccountRepository accountRepository;

    private boolean ranInsideUnitOfWork;

    private CloseAccountUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        lenient().when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(true);
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        useCase = new CloseAccountUseCaseAdapter(
                accountRepository, new CheckAccountOwnerPolicy(accountRepository), unitOfWork
        );
    }

    @Test
    void shouldCloseAndSaveAccountWhenBalanceIsZero() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.of(accountWithBalance("0.00")));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        useCase.execute(COMMAND);

        // then
        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(saved.capture());
        assertThat(saved.getValue().isClosed()).isTrue();
        assertThat(ranInsideUnitOfWork).isTrue();
    }

    @Test
    void shouldNotSaveWhenAccountStillHasBalance() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.of(accountWithBalance("0.01")));

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND)).isInstanceOf(AccountHasBalanceException.class);

        verify(accountRepository, never()).save(any());
    }

    @Test
    void shouldThrowNotFoundWhenAccountDoesNotExist() {
        // given
        when(accountRepository.findByIdWithLock(ACCOUNT_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND)).isInstanceOf(AccountNotFoundException.class);

        verify(accountRepository, never()).save(any());
    }

    private static Account accountWithBalance(String balance) {
        return new Account(
                ACCOUNT_ID, AccountNumber.restore("0000000001-8"), Money.of(balance), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );
    }

    @Test
    void shouldNotEvenLockTheAccountWhenItBelongsToSomeoneElse() {
        // when / then
        assertThatThrownBy(() -> useCase.execute(new CloseAccountCommand(UUID.randomUUID(), ACCOUNT_ID)))
                .isInstanceOf(AccountNotFoundException.class);

        verify(accountRepository, never()).findByIdWithLock(any());
    }
}
