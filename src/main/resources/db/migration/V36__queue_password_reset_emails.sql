-- The e-mails of the password resets wait here, in the database, instead of in a queue in memory: a crash or a mail
-- server down only delays them, and they are tried again. The request is recorded without a code; the code is made
-- (and its hash saved) only when the e-mail is sent, so no code waits for a delivery.
ALTER TABLE password_resets ALTER COLUMN code_hash DROP NOT NULL;

ALTER TABLE password_resets
    -- How many times the e-mail was tried (each try with a new code)
    ADD COLUMN delivery_attempts INTEGER NOT NULL DEFAULT 0,
    -- When the e-mail may be tried (again): a try that started waits a while, so two never run at once
    ADD COLUMN next_delivery_at TIMESTAMP WITHOUT TIME ZONE,
    -- When the mail server accepted it
    ADD COLUMN delivered_at TIMESTAMP WITHOUT TIME ZONE,
    -- The W3C traceparent of the request: the sending continues the same trace (OutboxTracing)
    ADD COLUMN trace_parent VARCHAR(55);

-- The requests made before this were sent at once, with their code: delivered, nothing to send
UPDATE password_resets SET delivery_attempts = 1, next_delivery_at = created_at, delivered_at = created_at;

ALTER TABLE password_resets
    ALTER COLUMN next_delivery_at SET NOT NULL,
    ADD CONSTRAINT password_resets_delivery_attempts_check CHECK (delivery_attempts >= 0),
    -- A code exists exactly when a try started; a delivered e-mail had a code
    ADD CONSTRAINT password_resets_code_after_delivery_check CHECK ((code_hash IS NULL) = (delivery_attempts = 0)),
    ADD CONSTRAINT password_resets_delivered_with_code_check CHECK (delivered_at IS NULL OR code_hash IS NOT NULL);

-- The scheduler, which looks for the e-mails due every few seconds: only the ones not sent yet are in the index
CREATE INDEX password_resets_due_idx ON password_resets (next_delivery_at)
    WHERE delivered_at IS NULL AND used_at IS NULL;
