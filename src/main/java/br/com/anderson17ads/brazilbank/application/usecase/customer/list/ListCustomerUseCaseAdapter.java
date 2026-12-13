package br.com.anderson17ads.brazilbank.application.usecase.customer.list;

import br.com.anderson17ads.brazilbank.application.command.customer.ListCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public class ListCustomerUseCaseAdapter implements ListCustomerUseCase {
    private final CustomerRepository customerRepository;

    public ListCustomerUseCaseAdapter(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Override
    public PageResult<Customer> execute(ListCustomerCommand command) {
        return customerRepository.findAll(command.getPage(), command.getSize());
    }
}
