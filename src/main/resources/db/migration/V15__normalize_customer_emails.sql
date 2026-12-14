-- Customer e-mails are now always stored trimmed and in lower case (see the Email value object):
-- before, Maria@example.com and maria@example.com could be registered as two different customers.
-- If two customers already differ only by case, this migration fails on customers_email_unique
-- and changes nothing: which one to keep is a business decision, not something to guess here.

UPDATE customers SET email = lower(trim(email)) WHERE email <> lower(trim(email));

ALTER TABLE customers ADD CONSTRAINT customers_email_normalized CHECK (email = lower(trim(email)));
