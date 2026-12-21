package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.CursorPageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.notification.NotificationResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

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

    /**
     * @param cursor the next_cursor of the previous page; null or empty for the first page
     */
    public static ListNotificationCommand toListCommand(UUID requesterId, UUID customerId, String cursor, int size) {
        return new ListNotificationCommand(requesterId, customerId, InboundPageMapper.toCursor(cursor), size);
    }

    public static CursorPageResponse<NotificationResponse> toPageResponse(CursorPage<Notification> page, int size) {
        return InboundPageMapper.toResponse(
                page, size, InboundNotificationMapper::toResponse, InboundNotificationMapper::positionOf
        );
    }

    private static PageCursor positionOf(Notification notification) {
        return PageCursor.of(notification.getCreatedAt(), notification.getId());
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
