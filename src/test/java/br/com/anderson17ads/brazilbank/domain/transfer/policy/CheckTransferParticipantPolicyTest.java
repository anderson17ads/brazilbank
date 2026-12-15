package br.com.anderson17ads.brazilbank.domain.transfer.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class CheckTransferParticipantPolicyTest {

    private static final UUID SENDER = UUID.randomUUID();
    private static final UUID RECEIVER = UUID.randomUUID();
    private static final UUID SOURCE_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();
    private static final Transfer TRANSFER = new Transfer(
            UUID.randomUUID(), SOURCE_ID, TARGET_ID, Money.of("25.00"), UUID.randomUUID(), LocalDateTime.now()
    );

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private CheckTransferParticipantPolicy policy;

    @BeforeEach
    void setUp() {
        lenient().when(accountRepository.existsByIdAndCustomerId(SOURCE_ID, SENDER)).thenReturn(true);
        lenient().when(accountRepository.existsByIdAndCustomerId(TARGET_ID, RECEIVER)).thenReturn(true);
    }

    @Test
    void shouldPassForWhoSentAndForWhoReceived() {
        assertThatCode(() -> policy.validate(TRANSFER, SENDER)).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate(TRANSFER, RECEIVER)).doesNotThrowAnyException();
    }

    @Test
    void shouldReportTheTransferAsNotFoundToAnyoneElse() {
        assertThatThrownBy(() -> policy.validate(TRANSFER, UUID.randomUUID()))
                .isInstanceOf(TransferNotFoundException.class)
                .hasMessage(String.format("Transfer %s not found", TRANSFER.getId()));
    }
}
