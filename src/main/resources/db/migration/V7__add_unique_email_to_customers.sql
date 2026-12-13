-- The CheckCustomerAlreadyExistsByEmailPolicy checks and then saves (check-then-act):
-- two simultaneous sign-ups with the same e-mail both pass it. Only the database can guarantee uniqueness.

ALTER TABLE customers ADD CONSTRAINT customers_email_unique UNIQUE (email);
