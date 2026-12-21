package br.com.anderson17ads.brazilbank.domain.notification;

import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.util.UUID;

public interface NotificationRepository {
    Notification save(Notification notification);

    boolean existsByTransferId(UUID transferId);

    /**
     * The customer's newest notifications (ties ordered by id, so pages never repeat or skip rows).
     */
    CursorPage<Notification> findByCustomerId(UUID customerId, int size);

    /**
     * The customer's notifications older than the cursor: the page after the one that ended there.
     */
    CursorPage<Notification> findByCustomerIdAfter(UUID customerId, PageCursor after, int size);
}
