package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCredentialEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface JpaCredentialRepository extends JpaRepository<JpaCredentialEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JpaCredentialEntity> findWithLockByCustomerId(UUID customerId);
}
