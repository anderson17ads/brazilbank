package br.com.anderson17ads.brazilbank.application.usecase.transfer.findById;

import br.com.anderson17ads.brazilbank.application.command.transfer.FindByIdTransferCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;
import br.com.anderson17ads.brazilbank.domain.transfer.policy.CheckTransferParticipantPolicy;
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
class FindByIdTransferUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID TRANSFER_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferRepository transferRepository;

    private FindByIdTransferUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new FindByIdTransferUseCaseAdapter(
                transferRepository, new CheckTransferParticipantPolicy(accountRepository)
        );
    }

    @Test
    void shouldReturnTransferWhenCustomerTookPartInIt() {
        // given
        Transfer transfer = new Transfer(
                TRANSFER_ID, UUID.randomUUID(), UUID.randomUUID(), Money.of("25.00"), UUID.randomUUID(), LocalDateTime.now()
        );
        when(transferRepository.findById(TRANSFER_ID)).thenReturn(Optional.of(transfer));
        when(accountRepository.existsByIdAndCustomerId(transfer.getSourceAccountId(), CUSTOMER_ID)).thenReturn(true);

        // when
        Transfer result = useCase.execute(new FindByIdTransferCommand(CUSTOMER_ID, TRANSFER_ID));

        // then
        assertThat(result).isSameAs(transfer);
    }

    @Test
    void shouldThrowNotFoundWhenTransferDoesNotExist() {
        // given
        when(transferRepository.findById(TRANSFER_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new FindByIdTransferCommand(CUSTOMER_ID, TRANSFER_ID)))
                .isInstanceOf(TransferNotFoundException.class)
                .hasMessage(String.format("Transfer %s not found", TRANSFER_ID));
    }
}
