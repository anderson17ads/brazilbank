package br.com.anderson17ads.brazilbank.domain.notification;

import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.util.UUID;

public interface NotificationRepository {
    Notification save(Notification notification);

    boolean existsByTransferId(UUID transferId);

    /**
     * One page of the customer's notifications, newest first (ties ordered by id, so pages never repeat or skip rows).
     */
    PageResult<Notification> findByCustomerId(UUID customerId, int page, int size);
}
