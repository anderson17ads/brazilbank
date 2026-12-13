-- A closed account (deleted_at set) must have zero balance: closing never leaves money behind.
-- The domain enforces it in Account.close(); the database guarantees it even if a future path bypasses the domain.

ALTER TABLE accounts ADD CONSTRAINT accounts_closed_with_zero_balance CHECK (deleted_at IS NULL OR balance = 0);
