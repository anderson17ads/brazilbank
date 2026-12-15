package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository {
    Account save(Account account);

    /**
     * Only for reading. To change the balance, use {@link #findByIdWithLock}.
     */
    Optional<Account> findById(UUID id);

    /**
     * Loads the account and locks it until the current unit of work ends: other operations
     * that lock the same account wait for their turn instead of failing.
     */
    Optional<Account> findByIdWithLock(UUID id);

    /**
     * One page of the accounts of the customer, newest first (ties ordered by id, so pages never repeat or skip rows).
     */
    PageResult<Account> findByCustomerId(UUID customerId, int page, int size);
    boolean existsByIdAndCustomerId(UUID id, UUID customerId);
    /**
     * Number of open (not closed) accounts of the customer.
     */
    long countOpenByCustomerId(UUID customerId);

    /**
     * Next value of the account number sequence. Unique even with several app instances;
     * values used by failed openings are skipped (gaps are expected).
     */
    long nextAccountNumber();
}
