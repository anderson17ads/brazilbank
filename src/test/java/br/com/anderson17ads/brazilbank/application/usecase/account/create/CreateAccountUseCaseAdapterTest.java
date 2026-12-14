package br.com.anderson17ads.brazilbank.application.usecase.account.create;

import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.MaxAccountsPerCustomerExceededException;
import br.com.anderson17ads.brazilbank.domain.account.policy.AccountNumberPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.MaxAccountsPerCustomerPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
class CreateAccountUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final CreateAccountCommand COMMAND =
            new CreateAccountCommand(new BigDecimal("500.00"), CUSTOMER_ID, AccountType.CHECKING);

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    private boolean ranInsideUnitOfWork;

    private CreateAccountUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };

        useCase = new CreateAccountUseCaseAdapter(
                accountRepository,
                customerRepository,
                new AccountNumberPolicy(accountRepository),
                new CheckCustomerExistsByUuidPolicy(customerRepository),
                new MaxAccountsPerCustomerPolicy(accountRepository),
                unitOfWork
        );
    }

    @Test
    void shouldLockCustomerBeforeCountingAccountsInsideUnitOfWork() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(true);
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(2L);
        when(accountRepository.nextAccountNumber()).thenReturn(1L);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        useCase.execute(COMMAND);

        // then
        InOrder order = inOrder(customerRepository, accountRepository);
        order.verify(customerRepository).lockById(CUSTOMER_ID);
        order.verify(accountRepository).countOpenByCustomerId(CUSTOMER_ID);
        order.verify(accountRepository).save(any(Account.class));

        assertThat(ranInsideUnitOfWork).isTrue();
    }

    @Test
    void shouldOpenAccountWhenCustomerExistsAndIsBelowTheLimit() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(true);
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(0L);
        when(accountRepository.nextAccountNumber()).thenReturn(1L);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Account result = useCase.execute(COMMAND);

        // then
        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(saved.capture());

        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getValue().getBalance()).isEqualTo(Money.of(COMMAND.getBalance()));
        assertThat(saved.getValue().getType()).isEqualTo(AccountType.CHECKING);
        assertThat(saved.getValue().getNumber()).isEqualTo(AccountNumber.fromSequence(1));
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
        assertThat(result).isSameAs(saved.getValue());
    }

    @Test
    void shouldNotOpenAccountWhenInitialBalanceHasMoreThanTwoDecimalPlaces() {
        // given
        CreateAccountCommand command = new CreateAccountCommand(new BigDecimal("10.555"), CUSTOMER_ID, AccountType.CHECKING);

        // when / then
        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessage("Amount must have at most 2 decimal places");

        verify(customerRepository, never()).lockById(any());
        verify(accountRepository, never()).save(any());
    }

    @Test
    void shouldNotOpenAccountWhenCustomerDoesNotExist() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(CustomerNotFoundException.class);

        verify(accountRepository, never()).save(any());
    }

    @Test
    void shouldNotOpenAccountWhenCustomerAlreadyHasTheMaximumNumberOfAccounts() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(true);
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(3L);

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(MaxAccountsPerCustomerExceededException.class);

        verify(accountRepository, never()).save(any());
    }
}
