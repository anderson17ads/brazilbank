package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaOutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JpaOutboxEventRepository extends JpaRepository<JpaOutboxEventEntity, UUID> {
}
