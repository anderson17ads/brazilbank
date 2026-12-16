package br.com.anderson17ads.brazilbank.adapters.inbound.listeners;

import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundNotificationMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * The messaging counterpart of a controller: only translates the message and calls the use case.
 * If it throws, the message is retried and then goes to the dead letter queue (see application.yml).
 */
@Component
public class TransferNotificationListener {
    public static final String QUEUE = "notification.transfer-completed";
    static final String MDC_KEY = "transfer_id";

    private static final Logger LOGGER = LoggerFactory.getLogger(TransferNotificationListener.class);

    private final NotifyTransferUseCase notifyTransferUseCase;

    public TransferNotificationListener(NotifyTransferUseCase notifyTransferUseCase) {
        this.notifyTransferUseCase = notifyTransferUseCase;
    }

    @RabbitListener(queues = QUEUE)
    public void onTransferCompleted(TransferCompletedMessage message) {
        // There is no HTTP request here: the transfer id is what ties these log lines to the transfer.
        MDC.put(MDC_KEY, String.valueOf(message.getTransferId()));
        try {
            notifyTransferUseCase.execute(InboundNotificationMapper.toCommand(message));
            LOGGER.info("Transfer notifications recorded");
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
