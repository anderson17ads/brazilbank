-- birth_date belongs to customers; it was added to accounts by mistake.

ALTER TABLE accounts DROP COLUMN birth_date;
