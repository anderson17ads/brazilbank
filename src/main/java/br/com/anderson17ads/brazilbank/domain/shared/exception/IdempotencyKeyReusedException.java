package br.com.anderson17ads.brazilbank.domain.shared.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

import java.util.UUID;

public class IdempotencyKeyReusedException extends BusinessRuleException {
    public IdempotencyKeyReusedException(UUID idempotencyKey) {
        super(String.format("Idempotency key %s was already used for a different operation", idempotencyKey));
    }
}
