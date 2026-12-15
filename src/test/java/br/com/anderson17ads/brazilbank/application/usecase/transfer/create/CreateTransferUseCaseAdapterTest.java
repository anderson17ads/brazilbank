package br.com.anderson17ads.brazilbank.application.usecase.transfer.create;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.InvalidTransferException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateTransferUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID LOWER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID HIGHER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID TRANSFER_ID = UUID.randomUUID();
    private static final UUID KEY = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransferEventOutbox transferEventOutbox;

    private boolean ranInsideUnitOfWork;

    private CreateTransferUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        lenient().when(accountRepository.existsByIdAndCustomerId(any(), eq(CUSTOMER_ID))).thenReturn(true);
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };

        useCase = new CreateTransferUseCaseAdapter(
                accountRepository,
                new CheckAccountOwnerPolicy(accountRepository),
                transferRepository,
                transactionRepository,
                new TransactionFactory(),
                transferEventOutbox,
                unitOfWork
        );
    }

    @Test
    void shouldMoveMoneyAndRecordBothLegsWhenTransferIsValid() {
        // given
        givenAccount(LOWER_ID, "100.00");
        givenAccount(HIGHER_ID, "50.00");
        givenRepositoriesSave();

        // when
        Transfer result = useCase.execute(new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("30.00"), KEY));

        // then
        ArgumentCaptor<Account> savedAccounts = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository, times(2)).save(savedAccounts.capture());
        assertThat(savedAccounts.getAllValues().get(0).getBalance()).isEqualTo(Money.of("70.00"));
        assertThat(savedAccounts.getAllValues().get(1).getBalance()).isEqualTo(Money.of("80.00"));

        ArgumentCaptor<Transaction> savedTransactions = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(savedTransactions.capture());
        List<Transaction> legs = savedTransactions.getAllValues();
        assertThat(legs.get(0).getType()).isEqualTo(TransactionType.TRANSFER_OUT);
        assertThat(legs.get(0).getAccountId()).isEqualTo(LOWER_ID);
        assertThat(legs.get(0).getBalanceAfter()).isEqualTo(Money.of("70.00"));
        assertThat(legs.get(1).getType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(legs.get(1).getAccountId()).isEqualTo(HIGHER_ID);
        assertThat(legs.get(1).getBalanceAfter()).isEqualTo(Money.of("80.00"));
        assertThat(legs).extracting(Transaction::getTransferId).containsOnly(TRANSFER_ID);

        ArgumentCaptor<TransferCompletedEvent> event = ArgumentCaptor.forClass(TransferCompletedEvent.class);
        verify(transferEventOutbox).add(event.capture());
        assertThat(event.getValue().getTransferId()).isEqualTo(TRANSFER_ID);
        assertThat(event.getValue().getSourceAccountId()).isEqualTo(LOWER_ID);
        assertThat(event.getValue().getTargetAccountId()).isEqualTo(HIGHER_ID);
        assertThat(event.getValue().getAmount()).isEqualTo(Money.of("30.00"));
        assertThat(event.getValue().getOccurredAt()).isEqualTo(result.getCreatedAt());

        assertThat(result.getId()).isEqualTo(TRANSFER_ID);
        assertThat(result.getIdempotencyKey()).isEqualTo(KEY);
        assertThat(ranInsideUnitOfWork).isTrue();
    }

    @Test
    void shouldLockLowerIdFirstWhenSourceHasTheLowerId() {
        assertLowerIdIsLockedFirst(new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("10.00"), KEY));
    }

    @Test
    void shouldLockLowerIdFirstWhenTargetHasTheLowerId() {
        assertLowerIdIsLockedFirst(new CreateTransferCommand(CUSTOMER_ID, HIGHER_ID, LOWER_ID, new BigDecimal("10.00"), KEY));
    }

    @Test
    void shouldNotSaveAnythingWhenSourceBalanceIsInsufficient() {
        // given
        givenAccount(LOWER_ID, "20.00");
        givenAccount(HIGHER_ID, "50.00");

        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("20.01"), KEY)
        ))
                .isInstanceOf(InsufficientBalanceException.class);

        assertNothingSaved();
    }

    @Test
    void shouldNotSaveAnythingWhenTargetAccountDoesNotExist() {
        // given
        givenAccount(LOWER_ID, "100.00");
        when(accountRepository.findByIdWithLock(HIGHER_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("10.00"), KEY)
        ))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage(String.format("Account %s not found", HIGHER_ID));

        assertNothingSaved();
    }

    @Test
    void shouldNotLockAnyAccountWhenSourceAndTargetAreTheSame() {
        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, LOWER_ID, new BigDecimal("10.00"), KEY)
        ))
                .isInstanceOf(InvalidTransferException.class);

        verifyNoInteractions(accountRepository, transferRepository, transactionRepository, transferEventOutbox);
    }

    @Test
    void shouldReturnOriginalTransferWithoutMovingMoneyWhenKeyIsRepeated() {
        // given
        givenAccount(LOWER_ID, "0.00");
        givenAccount(HIGHER_ID, "50.00");
        Transfer original = givenTransferAlreadyRecorded("30.00");

        // when
        Transfer result = useCase.execute(new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("30.00"), KEY));

        // then
        assertThat(result).isSameAs(original);
        assertNothingSaved();
    }

    @Test
    void shouldThrowExceptionWhenKeyWasUsedForADifferentTransfer() {
        // given
        givenAccount(LOWER_ID, "100.00");
        givenAccount(HIGHER_ID, "50.00");
        givenTransferAlreadyRecorded("30.00");

        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("40.00"), KEY)
        ))
                .isInstanceOf(IdempotencyKeyReusedException.class)
                .hasMessage(String.format("Idempotency key %s was already used for a different operation", KEY));

        assertNothingSaved();
    }

    @Test
    void shouldLookUpTheKeyOnlyAfterLockingBothAccounts() {
        // given
        givenAccount(LOWER_ID, "100.00");
        givenAccount(HIGHER_ID, "100.00");
        givenRepositoriesSave();

        // when
        useCase.execute(new CreateTransferCommand(CUSTOMER_ID, HIGHER_ID, LOWER_ID, new BigDecimal("10.00"), KEY));

        // then
        InOrder order = inOrder(accountRepository, transferRepository);
        order.verify(accountRepository).findByIdWithLock(HIGHER_ID);
        order.verify(transferRepository).findBySourceAccountIdAndIdempotencyKey(HIGHER_ID, KEY);
        order.verify(transferRepository).save(any());
    }

    private Transfer givenTransferAlreadyRecorded(String amount) {
        Transfer original = new Transfer(TRANSFER_ID, LOWER_ID, HIGHER_ID, Money.of(amount), KEY, LocalDateTime.now());
        when(transferRepository.findBySourceAccountIdAndIdempotencyKey(LOWER_ID, KEY)).thenReturn(Optional.of(original));
        return original;
    }

    private void assertLowerIdIsLockedFirst(CreateTransferCommand command) {
        // given
        givenAccount(LOWER_ID, "100.00");
        givenAccount(HIGHER_ID, "100.00");
        givenRepositoriesSave();

        // when
        useCase.execute(command);

        // then
        InOrder order = inOrder(accountRepository);
        order.verify(accountRepository).findByIdWithLock(LOWER_ID);
        order.verify(accountRepository).findByIdWithLock(HIGHER_ID);
    }

    private void givenAccount(UUID id, String balance) {
        when(accountRepository.findByIdWithLock(id)).thenReturn(Optional.of(new Account(
                id, AccountNumber.restore("0000000001-8"), Money.of(balance), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        )));
    }

    private void givenRepositoriesSave() {
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(transferRepository.save(any(Transfer.class))).thenAnswer(invocation -> {
            Transfer transfer = invocation.getArgument(0);
            return new Transfer(
                    TRANSFER_ID, transfer.getSourceAccountId(), transfer.getTargetAccountId(),
                    transfer.getAmount(), transfer.getIdempotencyKey(), transfer.getCreatedAt()
            );
        });
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void assertNothingSaved() {
        verify(accountRepository, never()).save(any());
        verify(transferRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
        verify(transferEventOutbox, never()).add(any());
    }

    @Test
    void shouldNotSaveAnythingWhenTargetAccountIsClosed() {
        // given
        givenAccount(LOWER_ID, "100.00");
        when(accountRepository.findByIdWithLock(HIGHER_ID)).thenReturn(Optional.of(new Account(
                HIGHER_ID, AccountNumber.restore("0000000002-6"), Money.ZERO, UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, LocalDateTime.now(), 0L
        )));

        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(CUSTOMER_ID, LOWER_ID, HIGHER_ID, new BigDecimal("10.00"), KEY)
        ))
                .isInstanceOf(AccountClosedException.class);

        assertNothingSaved();
    }

    @Test
    void shouldNotLockAnyAccountWhenSourceBelongsToSomeoneElse() {
        // given
        UUID intruder = UUID.randomUUID();
        lenient().when(accountRepository.existsByIdAndCustomerId(HIGHER_ID, intruder)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(
                new CreateTransferCommand(intruder, LOWER_ID, HIGHER_ID, new BigDecimal("10.00"), KEY)
        ))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage(String.format("Account %s not found", LOWER_ID));

        verify(accountRepository, never()).findByIdWithLock(any());
        assertNothingSaved();
    }
}
