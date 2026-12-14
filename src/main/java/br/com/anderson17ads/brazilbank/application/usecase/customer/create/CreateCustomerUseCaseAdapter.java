package br.com.anderson17ads.brazilbank.application.usecase.customer.create;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByDocumentPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByEmailPolicy;

public class CreateCustomerUseCaseAdapter implements CreateCustomerUseCase {
    private final CustomerRepository customerRepository;
    private final CredentialRepository credentialRepository;
    private final CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy;
    private final CheckCustomerAlreadyExistsByDocumentPolicy checkCustomerAlreadyExistsByDocumentPolicy;
    private final PasswordHasher passwordHasher;
    private final UnitOfWork unitOfWork;

    public CreateCustomerUseCaseAdapter(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy,
            CheckCustomerAlreadyExistsByDocumentPolicy checkCustomerAlreadyExistsByDocumentPolicy,
            PasswordHasher passwordHasher,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.checkCustomerAlreadyExistsByEmailPolicy = checkCustomerAlreadyExistsByEmailPolicy;
        this.checkCustomerAlreadyExistsByDocumentPolicy = checkCustomerAlreadyExistsByDocumentPolicy;
        this.passwordHasher = passwordHasher;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Customer execute(CreateCustomerCommand command) {
        Email email = Email.of(command.getEmail());
        Document document = Document.of(command.getDocument());
        Password password = Password.of(command.getPassword());
        checkCustomerAlreadyExistsByEmailPolicy.validate(email);
        checkCustomerAlreadyExistsByDocumentPolicy.validate(document);

        Customer customer = new Customer(
                command.getName(),
                email,
                document,
                command.getPhone(),
                command.getBirthDate()
        );

        // Hashing is slow on purpose, so it runs before the transaction instead of holding a connection.
        String passwordHash = passwordHasher.hash(password);
        return unitOfWork.execute(() -> register(customer, passwordHash));
    }

    private Customer register(Customer customer, String passwordHash) {
        Customer saved = customerRepository.save(customer);
        credentialRepository.save(new Credential(saved.getId(), passwordHash));
        return saved;
    }
}
