package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;

public class CheckCustomerAlreadyExistsByDocumentPolicy {
    private final CustomerRepository customerRepository;

    public CheckCustomerAlreadyExistsByDocumentPolicy(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public void validate(Document document) {
        if (customerRepository.existsByDocument(document)) {
            throw new CustomerAlreadyExistsException(document);
        }
    }
}
