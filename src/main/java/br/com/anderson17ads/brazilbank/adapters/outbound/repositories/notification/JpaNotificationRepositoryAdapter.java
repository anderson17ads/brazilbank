package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundNotificationMapper;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaNotificationRepositoryAdapter implements NotificationRepository {
    private final JpaNotificationRepository jpaNotificationRepository;

    public JpaNotificationRepositoryAdapter(JpaNotificationRepository jpaNotificationRepository) {
        this.jpaNotificationRepository = jpaNotificationRepository;
    }

    @Override
    public Notification save(Notification notification) {
        return OutboundNotificationMapper.toDomain(
                jpaNotificationRepository.save(new JpaNotificationEntity(notification))
        );
    }

    @Override
    public boolean existsByTransferId(UUID transferId) {
        return jpaNotificationRepository.existsByTransferId(transferId);
    }

    @Override
    public CursorPage<Notification> findByCustomerId(UUID customerId, int size) {
        return toPage(jpaNotificationRepository.findNewest(customerId.toString(), size + 1), size);
    }

    @Override
    public CursorPage<Notification> findByCustomerIdAfter(UUID customerId, PageCursor after, int size) {
        return toPage(jpaNotificationRepository.findOlderThan(
                customerId.toString(), after.getCreatedAt(), after.getId().toString(), size + 1
        ), size);
    }

    /**
     * Asks for one row more than the page: if it comes, there is a next page.
     */
    private static CursorPage<Notification> toPage(List<JpaNotificationEntity> rows, int size) {
        List<Notification> notifications = rows.stream()
                .map(OutboundNotificationMapper::toDomain)
                .collect(Collectors.toList());
        return CursorPage.fromOneMoreThan(notifications, size);
    }
}
