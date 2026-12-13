-- Every account must belong to an existing customer (no orphan accounts).
ALTER TABLE accounts
    ADD CONSTRAINT accounts_customer_id_fkey FOREIGN KEY (customer_id) REFERENCES customers (id);

-- PostgreSQL does not index foreign keys automatically. This index serves
-- MaxAccountsPerCustomerPolicy (count by customer on every account opening) and future "accounts of a customer" queries.
CREATE INDEX accounts_customer_id_idx ON accounts (customer_id);
