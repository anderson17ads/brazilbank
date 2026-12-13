-- GET /customers and GET /accounts are paginated newest first (created_at DESC, id DESC).
-- These indexes let the database read a page straight from the index instead of sorting the whole table.

CREATE INDEX customers_created_at_id_idx ON customers (created_at DESC, id DESC);
CREATE INDEX accounts_created_at_id_idx ON accounts (created_at DESC, id DESC);
