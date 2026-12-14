package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JpaNotificationRepository extends JpaRepository<JpaNotificationEntity, UUID> {
    boolean existsByTransferId(UUID transferId);

    Page<JpaNotificationEntity> findByCustomerId(UUID customerId, Pageable pageable);
}
