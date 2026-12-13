-- Account history (the base for the statement). Rows are append-only: never updated or deleted.

CREATE TABLE transactions (
    id            UUID           NOT NULL,
    account_id    UUID           NOT NULL,
    type          VARCHAR(20)    NOT NULL,
    amount        NUMERIC(19, 2) NOT NULL,
    balance_after NUMERIC(19, 2) NOT NULL,
    created_at    TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT transactions_pkey PRIMARY KEY (id),
    CONSTRAINT transactions_account_fk FOREIGN KEY (account_id) REFERENCES accounts (id)
);

-- The statement reads "transactions of one account, newest first": this index serves that query
-- without scanning the whole table, which matters as the volume grows.
CREATE INDEX transactions_account_created_at_idx ON transactions (account_id, created_at DESC);
