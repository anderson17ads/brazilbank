package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;

public class CheckCustomerAlreadyExistsByEmailPolicy {
    private final CustomerRepository customerRepository;

    public CheckCustomerAlreadyExistsByEmailPolicy(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public void validate(Email email) {
        if (customerRepository.existsByEmail(email)) {
            throw new CustomerAlreadyExistsException(email);
        }
    }
}
