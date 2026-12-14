package br.com.anderson17ads.brazilbank.application.usecase.transaction.findById;

import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import br.com.anderson17ads.brazilbank.domain.transaction.exception.TransactionNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FindByIdTransactionUseCaseAdapterTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID TRANSACTION_ID = UUID.randomUUID();

    @Mock
    private TransactionRepository transactionRepository;

    private FindByIdTransactionUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new FindByIdTransactionUseCaseAdapter(transactionRepository);
    }

    @Test
    void shouldReturnTransactionWhenItBelongsToTheAccount() {
        // given
        Transaction transaction = new Transaction(
                TRANSACTION_ID, ACCOUNT_ID, TransactionType.DEPOSIT, Money.of("10.00"),
                Money.of("110.00"), LocalDateTime.now(), null, UUID.randomUUID()
        );
        when(transactionRepository.findByIdAndAccountId(TRANSACTION_ID, ACCOUNT_ID)).thenReturn(Optional.of(transaction));

        // when
        Transaction result = useCase.execute(new FindByIdTransactionCommand(ACCOUNT_ID, TRANSACTION_ID));

        // then
        assertThat(result).isSameAs(transaction);
    }

    @Test
    void shouldThrowNotFoundWhenTransactionDoesNotBelongToTheAccount() {
        // given
        when(transactionRepository.findByIdAndAccountId(TRANSACTION_ID, ACCOUNT_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new FindByIdTransactionCommand(ACCOUNT_ID, TRANSACTION_ID)))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessage(String.format("Transaction %s not found in account %s", TRANSACTION_ID, ACCOUNT_ID));
    }
}
