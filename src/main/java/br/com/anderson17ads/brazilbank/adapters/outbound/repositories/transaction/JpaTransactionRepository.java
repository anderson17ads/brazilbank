package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface JpaTransactionRepository extends JpaRepository<JpaTransactionEntity, UUID> {
    Page<JpaTransactionEntity> findByAccountId(UUID accountId, Pageable pageable);

    Optional<JpaTransactionEntity> findByIdAndAccountId(UUID id, UUID accountId);
    Optional<JpaTransactionEntity> findByAccountIdAndIdempotencyKey(UUID accountId, UUID idempotencyKey);

    boolean existsByAccountIdAndYieldDate(UUID accountId, LocalDate yieldDate);
}
