-- Transactional outbox: events are recorded in the same database transaction as the change they announce,
-- and sent to the message broker afterwards. The event exists if, and only if, the change was committed.

CREATE TABLE outbox_events (
    id         UUID         NOT NULL,
    type       VARCHAR(100) NOT NULL,
    payload    TEXT         NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT outbox_events_pkey PRIMARY KEY (id)
);
