package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.notification.NotificationResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;

import java.util.UUID;

public class InboundNotificationMapper {
    public static NotifyTransferCommand toCommand(TransferCompletedMessage message) {
        return new NotifyTransferCommand(
                message.getTransferId(),
                message.getSourceAccountId(),
                message.getTargetAccountId(),
                message.getAmount()
        );
    }

    public static ListNotificationCommand toListCommand(UUID requesterId, UUID customerId, int page, int size) {
        return new ListNotificationCommand(requesterId, customerId, page, size);
    }

    public static NotificationResponse toResponse(Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setCustomerId(notification.getCustomerId());
        response.setType(notification.getType());
        response.setMessage(notification.getMessage());
        response.setTransferId(notification.getTransferId());
        response.setCreatedAt(notification.getCreatedAt());
        return response;
    }
}
