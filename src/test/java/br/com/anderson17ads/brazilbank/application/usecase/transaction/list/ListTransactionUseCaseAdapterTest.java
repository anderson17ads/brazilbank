package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListTransactionUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();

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
    void shouldReturnRequestedPageWhenAccountBelongsToTheCustomer() {
        // given
        PageResult<Transaction> page = new PageResult<>(Collections.<Transaction>emptyList(), 2, 10, 25);
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(true);
        when(transactionRepository.findByAccountId(ACCOUNT_ID, 2, 10)).thenReturn(page);

        // when
        PageResult<Transaction> result = useCase.execute(new ListTransactionCommand(CUSTOMER_ID, ACCOUNT_ID, 2, 10));

        // then
        assertThat(result).isSameAs(page);
    }

    @Test
    void shouldThrowNotFoundInsteadOfEmptyPageWhenAccountDoesNotBelongToTheCustomer() {
        // given
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(new ListTransactionCommand(CUSTOMER_ID, ACCOUNT_ID, 0, 20)))
                .isInstanceOf(AccountNotFoundException.class);

        verify(transactionRepository, never()).findByAccountId(any(), anyInt(), anyInt());
    }
}
