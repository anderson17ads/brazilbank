-- Password resets: a code sent to the customer's e-mail lets them choose a new password without the current one.
-- One row per customer: a new request replaces the code. Only the hash of the code is kept (BCrypt, slow on purpose:
-- the code is short, and a fast hash of it would be reversed in seconds by whoever read this table).
CREATE TABLE password_resets (
    customer_id     UUID         NOT NULL,
    code_hash       VARCHAR(100) NOT NULL,
    created_at      TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    expires_at      TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    failed_attempts INTEGER      NOT NULL DEFAULT 0,
    used_at         TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT password_resets_pkey PRIMARY KEY (customer_id),
    CONSTRAINT password_resets_customer_fk FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT password_resets_failed_attempts_check CHECK (failed_attempts >= 0),
    CONSTRAINT password_resets_expires_after_created_check CHECK (expires_at > created_at)
);

-- The cleanup job, which deletes the expired ones
CREATE INDEX password_resets_expires_at_idx ON password_resets (expires_at);
