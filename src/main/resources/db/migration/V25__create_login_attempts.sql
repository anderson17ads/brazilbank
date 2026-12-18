-- Failed logins per e-mail, to lock it after too many in a short time (password guessing).
-- The key is the SHA-256 of the e-mail, not the e-mail: attempts with addresses of people who are not customers
-- are recorded too, and nobody needs to read them.
CREATE TABLE login_attempts (
    email_hash       VARCHAR(64) NOT NULL,
    failed_count     INTEGER     NOT NULL,
    first_failure_at TIMESTAMP WITHOUT TIME ZONE,
    locked_until     TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT login_attempts_pkey PRIMARY KEY (email_hash),
    CONSTRAINT login_attempts_failed_count_check CHECK (failed_count >= 0),
    CONSTRAINT login_attempts_email_hash_check CHECK (email_hash ~ '^[0-9a-f]{64}$')
);
