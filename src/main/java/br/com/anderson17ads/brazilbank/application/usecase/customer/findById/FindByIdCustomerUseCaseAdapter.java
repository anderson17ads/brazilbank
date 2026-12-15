package br.com.anderson17ads.brazilbank.application.usecase.customer.findById;

import br.com.anderson17ads.brazilbank.application.command.customer.FindByIdCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAccessPolicy;

public class FindByIdCustomerUseCaseAdapter implements FindByIdCustomerUseCase {
    private final CheckCustomerAccessPolicy checkCustomerAccessPolicy;
    private final CustomerRepository customerRepository;

    public FindByIdCustomerUseCaseAdapter(
            CheckCustomerAccessPolicy checkCustomerAccessPolicy,
            CustomerRepository customerRepository
    ) {
        this.checkCustomerAccessPolicy = checkCustomerAccessPolicy;
        this.customerRepository = customerRepository;
    }

    @Override
    public Customer execute(FindByIdCustomerCommand command) {
        checkCustomerAccessPolicy.validate(command.getCustomerId(), command.getRequesterId());

        return customerRepository.findById(command.getCustomerId())
                .orElseThrow(() -> new CustomerNotFoundException(command.getCustomerId()));
    }
}
