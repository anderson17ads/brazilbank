-- A transfer moves money between two accounts. It is recorded once here and as two
-- transactions (TRANSFER_OUT on the source, TRANSFER_IN on the target) linked by transfer_id.

CREATE TABLE transfers (
    id                UUID           NOT NULL,
    source_account_id UUID           NOT NULL,
    target_account_id UUID           NOT NULL,
    amount            NUMERIC(19, 2) NOT NULL,
    created_at        TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT transfers_pkey PRIMARY KEY (id),
    CONSTRAINT transfers_source_account_fk FOREIGN KEY (source_account_id) REFERENCES accounts (id),
    CONSTRAINT transfers_target_account_fk FOREIGN KEY (target_account_id) REFERENCES accounts (id),
    CONSTRAINT transfers_positive_amount CHECK (amount > 0),
    CONSTRAINT transfers_distinct_accounts CHECK (source_account_id <> target_account_id)
);

CREATE INDEX transfers_source_account_id_idx ON transfers (source_account_id);
CREATE INDEX transfers_target_account_id_idx ON transfers (target_account_id);

ALTER TABLE transactions
    ADD COLUMN transfer_id UUID,
    ADD CONSTRAINT transactions_transfer_fk FOREIGN KEY (transfer_id) REFERENCES transfers (id),
    -- Transfer legs always point to their transfer; deposits and withdrawals never do.
    ADD CONSTRAINT transactions_transfer_consistency
        CHECK ((type IN ('TRANSFER_OUT', 'TRANSFER_IN')) = (transfer_id IS NOT NULL));

CREATE INDEX transactions_transfer_id_idx ON transactions (transfer_id);
