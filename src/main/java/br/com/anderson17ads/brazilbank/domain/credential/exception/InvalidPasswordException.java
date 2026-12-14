package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class InvalidPasswordException extends BusinessRuleException {
    public InvalidPasswordException(String message) {
        super(message);
    }
}
