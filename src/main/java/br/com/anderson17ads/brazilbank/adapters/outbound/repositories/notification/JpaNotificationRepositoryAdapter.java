package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundNotificationMapper;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaNotificationRepositoryAdapter implements NotificationRepository {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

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
    public PageResult<Notification> findByCustomerId(UUID customerId, int page, int size) {
        Page<JpaNotificationEntity> result = jpaNotificationRepository.findByCustomerId(
                customerId,
                PageRequest.of(page, size, NEWEST_FIRST)
        );

        List<Notification> content = result.getContent()
                .stream()
                .map(OutboundNotificationMapper::toDomain)
                .collect(Collectors.toList());

        return new PageResult<>(content, page, size, result.getTotalElements());
    }
}
