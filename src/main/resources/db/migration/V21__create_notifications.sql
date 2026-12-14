CREATE TABLE notifications (
    id          UUID         NOT NULL,
    customer_id UUID         NOT NULL,
    transfer_id UUID         NOT NULL,
    type        VARCHAR(30)  NOT NULL,
    message     VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT notifications_pkey PRIMARY KEY (id),
    CONSTRAINT notifications_customer_fk FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT notifications_transfer_fk FOREIGN KEY (transfer_id) REFERENCES transfers (id),
    CONSTRAINT notifications_type_check CHECK (type IN ('TRANSFER_SENT', 'TRANSFER_RECEIVED')),
    -- A message delivered twice must not notify twice.
    CONSTRAINT notifications_transfer_type_unique UNIQUE (transfer_id, type)
);

CREATE INDEX notifications_customer_id_idx ON notifications (customer_id);
