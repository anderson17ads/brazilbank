package br.com.anderson17ads.brazilbank.adapters.inbound.listeners;

import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundNotificationMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * The messaging counterpart of a controller: only translates the message and calls the use case.
 * If it throws, the message is retried and then goes to the dead letter queue (see application.yml).
 */
@Component
public class TransferNotificationListener {
    public static final String QUEUE = "notification.transfer-completed";

    private final NotifyTransferUseCase notifyTransferUseCase;

    public TransferNotificationListener(NotifyTransferUseCase notifyTransferUseCase) {
        this.notifyTransferUseCase = notifyTransferUseCase;
    }

    @RabbitListener(queues = QUEUE)
    public void onTransferCompleted(TransferCompletedMessage message) {
        notifyTransferUseCase.execute(InboundNotificationMapper.toCommand(message));
    }
}
