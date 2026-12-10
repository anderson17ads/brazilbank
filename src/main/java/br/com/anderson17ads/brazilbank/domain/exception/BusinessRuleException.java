package br.com.anderson17ads.brazilbank.domain.exception;

public abstract class BusinessRuleException extends DomainException {
    protected BusinessRuleException(String message) {
        super(message);
    }
}
