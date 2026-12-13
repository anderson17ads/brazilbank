-- The statement orders by created_at DESC and then by id DESC: two transactions can share the same
-- timestamp, and without a tie-breaker a row could repeat or be skipped between pages.
-- The index now covers the whole ORDER BY, so the database reads a page straight from the index.

CREATE INDEX transactions_account_created_at_id_idx ON transactions (account_id, created_at DESC, id DESC);

DROP INDEX transactions_account_created_at_idx;
