package br.com.anderson17ads.brazilbank.domain.exception;

public abstract class NotFoundException extends DomainException {
    protected NotFoundException(String message) {
        super(message);
    }
}
