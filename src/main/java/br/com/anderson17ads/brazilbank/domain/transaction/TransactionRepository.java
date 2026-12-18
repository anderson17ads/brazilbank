package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository {
    Transaction save(Transaction transaction);

    Optional<Transaction> findByIdAndAccountId(UUID id, UUID accountId);
    Optional<Transaction> findByAccountIdAndIdempotencyKey(UUID accountId, UUID idempotencyKey);
    boolean existsYieldByAccountIdAndYieldDate(UUID accountId, LocalDate yieldDate);

    /**
     * One page of the account's history (the statement), newest first.
     * Transactions with the same timestamp are ordered by id, so pages never repeat or skip rows.
     */
    PageResult<Transaction> findByAccountId(UUID accountId, int page, int size);
}
