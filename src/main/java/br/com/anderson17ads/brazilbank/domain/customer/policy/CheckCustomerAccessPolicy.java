package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;

import java.util.UUID;

/**
 * Customers only see their own data. To them, any other customer does not exist.
 */
public class CheckCustomerAccessPolicy {

    public void validate(UUID customerId, UUID requesterId) {
        if (!customerId.equals(requesterId)) {
            throw new CustomerNotFoundException(customerId);
        }
    }
}
