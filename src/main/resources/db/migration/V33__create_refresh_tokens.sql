-- Refresh tokens: they get a new access token without the password, and, unlike access tokens, can be revoked.
-- Only the SHA-256 of the token is kept: whoever reads this table cannot use what is in it.
-- family_id groups the tokens of one login (a session). They all end at expires_at, counted from the login.
-- used_at: the token was exchanged for the next one. Used again, it is a sign of theft, and the session is revoked.
CREATE TABLE refresh_tokens (
    id          UUID        NOT NULL,
    customer_id UUID        NOT NULL,
    family_id   UUID        NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    created_at  TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    expires_at  TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    used_at     TIMESTAMP WITHOUT TIME ZONE,
    revoked_at  TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT refresh_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT refresh_tokens_customer_fk FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT refresh_tokens_token_hash_key UNIQUE (token_hash),
    CONSTRAINT refresh_tokens_token_hash_check CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT refresh_tokens_expires_after_created_check CHECK (expires_at > created_at)
);

-- The foreign key, and "end every session of the customer" (password change)
CREATE INDEX refresh_tokens_customer_id_idx ON refresh_tokens (customer_id);
-- "End this session" (logout, reuse)
CREATE INDEX refresh_tokens_family_id_idx ON refresh_tokens (family_id);
-- The cleanup job, which deletes the tokens of sessions that ended
CREATE INDEX refresh_tokens_expires_at_idx ON refresh_tokens (expires_at);
