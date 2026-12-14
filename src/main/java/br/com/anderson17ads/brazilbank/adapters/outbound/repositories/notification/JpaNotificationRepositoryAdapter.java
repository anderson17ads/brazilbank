package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundNotificationMapper;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;

import java.util.UUID;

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
}
