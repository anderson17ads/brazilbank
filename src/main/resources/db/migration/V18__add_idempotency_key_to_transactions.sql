-- Same protection transfers got in V17, now for deposits and withdrawals: repeating a request with the
-- same key returns the original transaction instead of changing the balance again.
-- Transfer legs have no key of their own: the key belongs to the transfer.

ALTER TABLE transactions ADD COLUMN idempotency_key UUID;

-- Deposits and withdrawals made before this rule had no key: their own id takes its place.
UPDATE transactions SET idempotency_key = id WHERE transfer_id IS NULL;

ALTER TABLE transactions
    ADD CONSTRAINT transactions_idempotency_key_consistency
        CHECK ((type IN ('DEPOSIT', 'WITHDRAWAL')) = (idempotency_key IS NOT NULL)),
    ADD CONSTRAINT transactions_account_idempotency_key_unique UNIQUE (account_id, idempotency_key);
