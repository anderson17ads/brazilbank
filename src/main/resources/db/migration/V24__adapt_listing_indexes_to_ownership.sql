-- Accounts are now listed by owner, newest first: one index filters and sorts.
-- It starts with customer_id, so it also serves the foreign key and replaces the index of V8.
CREATE INDEX accounts_customer_listing_idx ON accounts (customer_id, created_at DESC, id DESC);
DROP INDEX accounts_customer_id_idx;

-- Nothing lists all customers or all accounts any more: an unused index only makes writes slower.
DROP INDEX accounts_created_at_id_idx;
DROP INDEX customers_created_at_id_idx;
