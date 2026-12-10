package br.com.anderson17ads.brazilbank.application.usecase.customer.findById;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;

import java.util.UUID;

public class FindByIdCustomerUseCaseAdapter implements FindByIdCustomerUseCase {
    private final CustomerRepository customerRepository;

    public FindByIdCustomerUseCaseAdapter(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Override
    public Customer execute(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
    }
}
