package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;

import java.util.UUID;

public class CheckCustomerExistsByUuidPolicy {
    private final CustomerRepository customerRepository;

    public CheckCustomerExistsByUuidPolicy(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public void validate(UUID customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new CustomerNotFoundException(customerId);
        }
    }
}
