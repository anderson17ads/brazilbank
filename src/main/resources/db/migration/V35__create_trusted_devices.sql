-- Devices where a customer already logged in with the right password. A login from one counts its failures here, on
-- the device, and not on the e-mail (login_attempts): whoever locks the e-mail on purpose, with wrong passwords, does
-- not lock the customer out of their own devices.
-- Only the SHA-256 of the device token is kept, as for the refresh tokens: whoever reads this table cannot use it.
-- expires_at: the device is forgotten a while after the last login from it (each login moves it forward).
CREATE TABLE trusted_devices (
    id               UUID        NOT NULL,
    customer_id      UUID        NOT NULL,
    token_hash       VARCHAR(64) NOT NULL,
    created_at       TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    expires_at       TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    failed_count     INTEGER     NOT NULL,
    first_failure_at TIMESTAMP WITHOUT TIME ZONE,
    locked_until     TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT trusted_devices_pkey PRIMARY KEY (id),
    CONSTRAINT trusted_devices_customer_fk FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT trusted_devices_token_hash_key UNIQUE (token_hash),
    CONSTRAINT trusted_devices_token_hash_check CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT trusted_devices_failed_count_check CHECK (failed_count >= 0),
    CONSTRAINT trusted_devices_expires_after_created_check CHECK (expires_at > created_at)
);

-- The foreign key, and "forget every device of the customer" (password change and reset)
CREATE INDEX trusted_devices_customer_id_idx ON trusted_devices (customer_id);
-- The cleanup job, which deletes the forgotten devices
CREATE INDEX trusted_devices_expires_at_idx ON trusted_devices (expires_at);
