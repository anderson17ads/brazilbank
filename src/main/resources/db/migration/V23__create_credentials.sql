-- How a customer proves who they are. Kept apart from customers so that reading a customer never loads the
-- password hash. Customers registered before this table have no credential and cannot log in.

CREATE TABLE credentials (
    customer_id   UUID         NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT credentials_pkey PRIMARY KEY (customer_id),
    CONSTRAINT credentials_customer_fk FOREIGN KEY (customer_id) REFERENCES customers (id)
);
