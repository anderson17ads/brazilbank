-- Last line of defense: the domain already forbids negative balances,
-- but the database must never accept one, even if a future bug bypasses the domain.

ALTER TABLE accounts ADD CONSTRAINT accounts_balance_non_negative CHECK (balance >= 0);
