package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class InvalidAmountException extends BusinessRuleException {
    public InvalidAmountException(String message) {
        super(message);
    }
}
