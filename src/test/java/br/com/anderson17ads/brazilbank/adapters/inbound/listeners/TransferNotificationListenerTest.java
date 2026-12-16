package br.com.anderson17ads.brazilbank.adapters.inbound.listeners;

import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TransferNotificationListenerTest {

    private static final UUID TRANSFER_ID = UUID.randomUUID();

    @Mock
    private NotifyTransferUseCase notifyTransferUseCase;

    @InjectMocks
    private TransferNotificationListener listener;

    private TransferCompletedMessage message;

    @BeforeEach
    void setUp() {
        message = new TransferCompletedMessage();
        message.setTransferId(TRANSFER_ID);
        message.setSourceAccountId(UUID.randomUUID());
        message.setTargetAccountId(UUID.randomUUID());
        message.setAmount(new BigDecimal("25.00"));
    }

    @Test
    void shouldTranslateTheMessageAndCallTheUseCase() {
        // when
        listener.onTransferCompleted(message);

        // then
        ArgumentCaptor<NotifyTransferCommand> command = ArgumentCaptor.forClass(NotifyTransferCommand.class);
        verify(notifyTransferUseCase).execute(command.capture());
        assertThat(command.getValue().getTransferId()).isEqualTo(TRANSFER_ID);
    }

    @Test
    void shouldTagTheLogLinesWithTheTransferIdAndRemoveItAfterwards() {
        // given
        AtomicReference<String> duringProcessing = new AtomicReference<>();
        doAnswer(invocation -> {
            duringProcessing.set(MDC.get(TransferNotificationListener.MDC_KEY));
            return null;
        }).when(notifyTransferUseCase).execute(any());

        // when
        listener.onTransferCompleted(message);

        // then
        assertThat(duringProcessing.get()).isEqualTo(TRANSFER_ID.toString());
        assertThat(MDC.get(TransferNotificationListener.MDC_KEY)).isNull();
    }

    @Test
    void shouldRemoveTheTransferIdEvenWhenProcessingFails() {
        // given
        doThrow(new IllegalStateException("database down")).when(notifyTransferUseCase).execute(any());

        // when / then
        assertThatThrownBy(() -> listener.onTransferCompleted(message)).isInstanceOf(IllegalStateException.class);
        assertThat(MDC.get(TransferNotificationListener.MDC_KEY)).isNull();
    }
}
