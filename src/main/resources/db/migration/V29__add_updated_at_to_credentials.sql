-- When the password was last changed. NULL while it is still the one chosen at registration.

ALTER TABLE credentials ADD COLUMN updated_at TIMESTAMP WITHOUT TIME ZONE;
