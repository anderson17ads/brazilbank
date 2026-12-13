package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.util.UUID;

public interface TransactionRepository {
    Transaction save(Transaction transaction);

    /**
     * One page of the account's history (the statement), newest first.
     * Transactions with the same timestamp are ordered by id, so pages never repeat or skip rows.
     */
    PageResult<Transaction> findByAccountId(UUID accountId, int page, int size);
}
