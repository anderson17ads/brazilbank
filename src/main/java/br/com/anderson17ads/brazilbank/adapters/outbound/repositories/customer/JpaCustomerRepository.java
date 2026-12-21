package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface JpaCustomerRepository extends JpaRepository<JpaCustomerEntity, UUID> {
    Optional<JpaCustomerEntity> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByDocument(String document);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JpaCustomerEntity> findWithLockById(UUID id);
}