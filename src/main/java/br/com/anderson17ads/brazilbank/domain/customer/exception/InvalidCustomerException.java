package br.com.anderson17ads.brazilbank.domain.customer.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class InvalidCustomerException extends BusinessRuleException {
    public InvalidCustomerException(String message) {
        super(message);
    }
}
