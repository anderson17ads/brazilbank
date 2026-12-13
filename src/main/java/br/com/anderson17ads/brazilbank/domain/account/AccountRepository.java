package br.com.anderson17ads.brazilbank.domain.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository {
    Account save(Account account);
    Optional<Account> findById(UUID id);

    /**
     * Loads the account and locks it until the current unit of work ends: other operations
     * that lock the same account wait for their turn instead of failing.
     */
    Optional<Account> findByIdWithLock(UUID id);
    List<Account> findAll();
    long countByCustomerId(UUID customerId);

    /**
     * Next value of the account number sequence. Unique even with several app instances;
     * values used by failed openings are skipped (gaps are expected).
     */
    long nextAccountNumber();
}
