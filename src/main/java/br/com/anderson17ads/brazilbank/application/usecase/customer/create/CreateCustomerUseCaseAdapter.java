package br.com.anderson17ads.brazilbank.application.usecase.customer.create;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByEmailPolicy;

public class CreateCustomerUseCaseAdapter implements CreateCustomerUseCase {
    private final CustomerRepository customerRepository;
    private final CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy;

    public CreateCustomerUseCaseAdapter(
            CustomerRepository customerRepository,
            CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy
    ) {
        this.customerRepository = customerRepository;
        this.checkCustomerAlreadyExistsByEmailPolicy = checkCustomerAlreadyExistsByEmailPolicy;
    }

    @Override
    public Customer execute(CreateCustomerCommand command) {
        Email email = Email.of(command.getEmail());
        checkCustomerAlreadyExistsByEmailPolicy.validate(email);

        Customer customer = new Customer(
                command.getName(),
                email,
                command.getDocument(),
                command.getPhone(),
                command.getBirthDate()
        );

        return customerRepository.save(customer);
    }
}
