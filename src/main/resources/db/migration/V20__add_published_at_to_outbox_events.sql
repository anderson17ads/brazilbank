-- When the broker confirmed the event. NULL means it is still waiting to be sent.

ALTER TABLE outbox_events ADD COLUMN published_at TIMESTAMP WITHOUT TIME ZONE;

-- Partial index: holds only the pending events, so looking for them stays fast however large the history gets.
CREATE INDEX outbox_events_pending_idx ON outbox_events (created_at, id) WHERE published_at IS NULL;
