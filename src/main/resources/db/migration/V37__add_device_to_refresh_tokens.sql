-- The sessions screen (GET /auth/sessions) shows how the device of each session introduced itself: the User-Agent of
-- its login, cut to 200 characters. Copied to every token of the session; the cleanup deletes it with them.
-- Sessions started before this have none.
ALTER TABLE refresh_tokens ADD COLUMN device VARCHAR(200);

-- The open sessions of a customer, last used first: in a session, only the newest token is neither used nor revoked
CREATE INDEX refresh_tokens_open_sessions_idx ON refresh_tokens (customer_id, created_at DESC, family_id DESC)
    WHERE used_at IS NULL AND revoked_at IS NULL;
