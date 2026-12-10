-- AccountType was stored by ordinal (0, 1, 2). Store the enum name instead,
-- so adding or reordering enum values can no longer corrupt existing rows.

ALTER TABLE accounts
    ALTER COLUMN type TYPE VARCHAR(20)
    USING CASE type
        WHEN 0 THEN 'CHECKING'
        WHEN 1 THEN 'SAVINGS'
        WHEN 2 THEN 'PAYROLL'
    END;
