package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transfer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JpaTransferRepository extends JpaRepository<JpaTransferEntity, UUID> {
    Optional<JpaTransferEntity> findBySourceAccountIdAndIdempotencyKey(UUID sourceAccountId, UUID idempotencyKey);
}
