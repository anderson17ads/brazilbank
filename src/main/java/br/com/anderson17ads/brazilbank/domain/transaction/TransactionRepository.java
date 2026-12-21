package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository {
    Transaction save(Transaction transaction);

    Optional<Transaction> findByIdAndAccountId(UUID id, UUID accountId);
    Optional<Transaction> findByAccountIdAndIdempotencyKey(UUID accountId, UUID idempotencyKey);
    boolean existsYieldByAccountIdAndYieldDate(UUID accountId, LocalDate yieldDate);

    /**
     * The transactions of the account made at that moment or later, in any order.
     */
    List<Transaction> findByAccountIdMadeSince(UUID accountId, LocalDateTime since);

    /**
     * The first page of the account's history (the statement), newest first.
     * Transactions with the same timestamp are ordered by id, so pages never repeat or skip rows.
     */
    CursorPage<Transaction> findByAccountId(UUID accountId, int size);

    /**
     * The page of the statement that comes after the cursor: the transactions older than it.
     * As fast for the thousandth page as for the first, since the database starts reading right at the cursor.
     */
    CursorPage<Transaction> findByAccountIdAfter(UUID accountId, PageCursor after, int size);
}
