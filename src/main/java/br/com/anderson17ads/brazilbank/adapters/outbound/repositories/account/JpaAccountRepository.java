package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import javax.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface JpaAccountRepository extends JpaRepository<JpaAccountEntity, UUID> {
    Page<JpaAccountEntity> findByCustomerId(UUID customerId, Pageable pageable);

    boolean existsByIdAndCustomerId(UUID id, UUID customerId);

    long countByCustomerIdAndDeletedAtIsNull(UUID customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JpaAccountEntity> findWithLockById(UUID id);

    @Query(value = "SELECT nextval('account_number_seq')", nativeQuery = true)
    long nextAccountNumber();
}
