-- The cleanup job deletes events sent more than N days ago, oldest first. This partial index holds only the events
-- already sent, ordered by when, so each batch of the cleanup reads just the rows it deletes.
CREATE INDEX outbox_events_published_at_idx ON outbox_events (published_at) WHERE published_at IS NOT NULL;
