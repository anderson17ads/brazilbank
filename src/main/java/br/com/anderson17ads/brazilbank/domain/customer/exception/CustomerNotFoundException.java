package br.com.anderson17ads.brazilbank.domain.customer.exception;

import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;

import java.util.UUID;

public class CustomerNotFoundException extends NotFoundException {
    public CustomerNotFoundException(UUID customerId) {
        super(String.format("Customer %s not found", customerId));
    }
}
