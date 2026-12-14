package br.com.anderson17ads.brazilbank.domain.customer.exception;

import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class CustomerAlreadyExistsException extends BusinessRuleException {
    public CustomerAlreadyExistsException(Email email) {
        super(String.format("Customer %s already exists", email));
    }

    public CustomerAlreadyExistsException(Document document) {
        super(String.format("Customer with document %s already exists", document));
    }
}
