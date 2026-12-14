-- The client identifies each transfer it wants to make with a key. Repeating a request (e.g. after a
-- network failure) with the same key returns the original transfer instead of moving the money again.
-- The key is chosen by the client, so it is only unique within the source account.

ALTER TABLE transfers ADD COLUMN idempotency_key UUID;

-- Transfers made before this rule had no key: their own id is already unique, so it takes its place.
UPDATE transfers SET idempotency_key = id;

ALTER TABLE transfers
    ALTER COLUMN idempotency_key SET NOT NULL,
    ADD CONSTRAINT transfers_source_idempotency_key_unique UNIQUE (source_account_id, idempotency_key);

-- The unique constraint's index starts with source_account_id, so it also serves searches by source alone.
DROP INDEX transfers_source_account_id_idx;
