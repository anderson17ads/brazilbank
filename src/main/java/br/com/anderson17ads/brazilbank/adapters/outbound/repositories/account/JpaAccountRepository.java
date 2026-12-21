package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaAccountRepository extends JpaRepository<JpaAccountEntity, UUID> {
    String SAVINGS = "br.com.anderson17ads.brazilbank.domain.account.AccountType.SAVINGS";

    Page<JpaAccountEntity> findByCustomerId(UUID customerId, Pageable pageable);

    boolean existsByIdAndCustomerId(UUID id, UUID customerId);

    long countByCustomerIdAndDeletedAtIsNull(UUID customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JpaAccountEntity> findWithLockById(UUID id);

    /**
     * Open savings accounts with money, opened before {@code openedBefore}, in id order; the page size is the limit.
     * The type is written in the query, not passed as a parameter, so PostgreSQL can always use the partial index
     * accounts_open_savings_idx (V27), which holds only open savings accounts.
     */
    @Query("SELECT a.id FROM JpaAccountEntity a"
            + " WHERE a.type = " + SAVINGS + " AND a.deletedAt IS NULL AND a.balance > 0 AND a.createdAt < :openedBefore"
            + " ORDER BY a.id")
    List<UUID> findFirstYieldEligibleIds(@Param("openedBefore") LocalDateTime openedBefore, Pageable limit);

    /**
     * Same as {@link #findFirstYieldEligibleIds}, continuing after the last id of the previous page.
     */
    @Query("SELECT a.id FROM JpaAccountEntity a"
            + " WHERE a.type = " + SAVINGS + " AND a.deletedAt IS NULL AND a.balance > 0 AND a.createdAt < :openedBefore"
            + " AND a.id > :afterId ORDER BY a.id")
    List<UUID> findYieldEligibleIdsAfter(
            @Param("openedBefore") LocalDateTime openedBefore,
            @Param("afterId") UUID afterId,
            Pageable limit
    );

    @NativeQuery("SELECT nextval('account_number_seq')")
    long nextAccountNumber();
}
