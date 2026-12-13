-- Optimistic locking: every update increments the version and checks the previous one,
-- so two concurrent operations on the same account cannot silently overwrite each other.

ALTER TABLE accounts ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
