-- Savings accounts earn a yield every day, recorded as a YIELD transaction. yield_date is the day the yield
-- refers to (the payment itself happens after that day ends).

ALTER TABLE transactions
    ADD COLUMN yield_date DATE,
    -- Only yields have the date, and every yield has one.
    ADD CONSTRAINT transactions_yield_date_consistency CHECK ((type = 'YIELD') = (yield_date IS NOT NULL)),
    -- One yield per account per day, even if the job runs twice (two instances, a restart after a failure).
    ADD CONSTRAINT transactions_account_yield_date_unique UNIQUE (account_id, yield_date);

-- The yield job reads open savings accounts in id order, page after page ("after id X"). This partial index
-- holds only those accounts, so each page is a short index scan, however many other accounts exist.
CREATE INDEX accounts_open_savings_idx ON accounts (id) WHERE type = 'SAVINGS' AND deleted_at IS NULL;
