-- Columns created by Hibernate (ddl-auto) were nullable, although the domain requires them.
-- The database now mirrors the domain invariants, as the transactions table already does.
-- If an existing row has NULL in one of these columns, this migration fails on purpose:
-- fix the data with a new migration instead of losing the guarantee.

ALTER TABLE customers
    ALTER COLUMN name       SET NOT NULL,
    ALTER COLUMN email      SET NOT NULL,
    ALTER COLUMN document   SET NOT NULL,
    ALTER COLUMN phone      SET NOT NULL,
    ALTER COLUMN birth_date SET NOT NULL,
    ALTER COLUMN created_at SET NOT NULL;

ALTER TABLE accounts
    ALTER COLUMN number      SET NOT NULL,
    ALTER COLUMN balance     SET NOT NULL,
    ALTER COLUMN customer_id SET NOT NULL,
    ALTER COLUMN type        SET NOT NULL,
    ALTER COLUMN created_at  SET NOT NULL;
