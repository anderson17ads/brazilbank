package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;

public class InboundNotificationMapper {
    public static NotifyTransferCommand toCommand(TransferCompletedMessage message) {
        return new NotifyTransferCommand(
                message.getTransferId(),
                message.getSourceAccountId(),
                message.getTargetAccountId(),
                message.getAmount()
        );
    }
}
