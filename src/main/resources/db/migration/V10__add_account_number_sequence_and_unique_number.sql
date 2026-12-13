-- Account numbers now come from a database sequence (safe across restarts and multiple app instances),
-- formatted by AccountNumberPolicy as 10 digits plus a check digit (e.g. 0000000001-8).
-- Existing accounts keep their old numbers: a bank never renumbers an account.
-- The old format has 10 characters and the new one 12, so they can never collide.

CREATE SEQUENCE account_number_seq START WITH 1 MAXVALUE 9999999999;

ALTER TABLE accounts ADD CONSTRAINT accounts_number_unique UNIQUE (number);
