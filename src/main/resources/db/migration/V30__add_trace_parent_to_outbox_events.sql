-- The trace of the operation that recorded the event (W3C "traceparent", 55 characters today), so that sending it
-- seconds later continues the same trace. NULL when nothing was being traced.

ALTER TABLE outbox_events ADD COLUMN trace_parent VARCHAR(100);
