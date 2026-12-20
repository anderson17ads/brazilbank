package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionCursor;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListTransactionUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final CursorPage<Transaction> PAGE = new CursorPage<>(Collections.<Transaction>emptyList(), false);

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private ListTransactionUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new ListTransactionUseCaseAdapter(
                new CheckAccountOwnerPolicy(accountRepository), transactionRepository
        );
    }

    @Test
    void shouldReturnTheNewestTransactionsWhenThereIsNoCursor() {
        // given
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(true);
        when(transactionRepository.findByAccountId(ACCOUNT_ID, 10)).thenReturn(PAGE);

        // when
        CursorPage<Transaction> result = useCase.execute(new ListTransactionCommand(CUSTOMER_ID, ACCOUNT_ID, null, 10));

        // then
        assertThat(result).isSameAs(PAGE);
    }

    @Test
    void shouldReturnTheTransactionsOlderThanTheCursorWhenOneIsGiven() {
        // given
        TransactionCursor cursor = TransactionCursor.of(LocalDateTime.of(2025, 9, 30, 1, 0), UUID.randomUUID());
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(true);
        when(transactionRepository.findByAccountIdAfter(ACCOUNT_ID, cursor, 10)).thenReturn(PAGE);

        // when
        CursorPage<Transaction> result = useCase.execute(new ListTransactionCommand(CUSTOMER_ID, ACCOUNT_ID, cursor, 10));

        // then
        assertThat(result).isSameAs(PAGE);
    }

    @Test
    void shouldThrowNotFoundInsteadOfEmptyPageWhenAccountDoesNotBelongToTheCustomer() {
        // given: even with a cursor taken from someone else's statement
        TransactionCursor cursor = TransactionCursor.of(LocalDateTime.of(2025, 9, 30, 1, 0), UUID.randomUUID());
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(new ListTransactionCommand(CUSTOMER_ID, ACCOUNT_ID, cursor, 20)))
                .isInstanceOf(AccountNotFoundException.class);

        verifyNoInteractions(transactionRepository);
    }
}
