package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;

public class OutboundNotificationMapper {
    public static Notification toDomain(JpaNotificationEntity entity) {
        return new Notification(
                entity.getId(),
                entity.getCustomerId(),
                entity.getTransferId(),
                entity.getType(),
                entity.getMessage(),
                entity.getCreatedAt()
        );
    }
}
