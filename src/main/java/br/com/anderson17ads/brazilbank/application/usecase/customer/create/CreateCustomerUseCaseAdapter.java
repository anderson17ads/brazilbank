package br.com.anderson17ads.brazilbank.application.usecase.customer.create;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByDocumentPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByEmailPolicy;

public class CreateCustomerUseCaseAdapter implements CreateCustomerUseCase {
    private final CustomerRepository customerRepository;
    private final CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy;
    private final CheckCustomerAlreadyExistsByDocumentPolicy checkCustomerAlreadyExistsByDocumentPolicy;

    public CreateCustomerUseCaseAdapter(
            CustomerRepository customerRepository,
            CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy,
            CheckCustomerAlreadyExistsByDocumentPolicy checkCustomerAlreadyExistsByDocumentPolicy
    ) {
        this.customerRepository = customerRepository;
        this.checkCustomerAlreadyExistsByEmailPolicy = checkCustomerAlreadyExistsByEmailPolicy;
        this.checkCustomerAlreadyExistsByDocumentPolicy = checkCustomerAlreadyExistsByDocumentPolicy;
    }

    @Override
    public Customer execute(CreateCustomerCommand command) {
        Email email = Email.of(command.getEmail());
        Document document = Document.of(command.getDocument());
        checkCustomerAlreadyExistsByEmailPolicy.validate(email);
        checkCustomerAlreadyExistsByDocumentPolicy.validate(document);

        Customer customer = new Customer(
                command.getName(),
                email,
                document,
                command.getPhone(),
                command.getBirthDate()
        );

        return customerRepository.save(customer);
    }
}
