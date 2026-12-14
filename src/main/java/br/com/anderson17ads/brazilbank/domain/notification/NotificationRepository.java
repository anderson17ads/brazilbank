package br.com.anderson17ads.brazilbank.domain.notification;

import java.util.UUID;

public interface NotificationRepository {
    Notification save(Notification notification);

    boolean existsByTransferId(UUID transferId);
}
