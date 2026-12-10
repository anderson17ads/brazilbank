package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class InvalidAccountException extends BusinessRuleException {
    public InvalidAccountException(String message) {
        super(message);
    }
}
