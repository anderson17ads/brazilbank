-- Notifications of a customer are listed newest first (id breaks ties, so pages never repeat or skip rows).
-- The new index starts with customer_id, so it also replaces the old one.

CREATE INDEX notifications_customer_listing_idx ON notifications (customer_id, created_at DESC, id DESC);
DROP INDEX notifications_customer_id_idx;
