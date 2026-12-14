package br.com.anderson17ads.brazilbank.infrastructure.config.customer;

import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.customer.list.ListCustomerUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.customer.list.ListCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByDocumentPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByEmailPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CustomerUseCaseConfig {
    @Bean
    public CreateCustomerUseCase createCustomerUseCase(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            CheckCustomerAlreadyExistsByEmailPolicy checkCustomerAlreadyExistsByEmailPolicy,
            CheckCustomerAlreadyExistsByDocumentPolicy checkCustomerAlreadyExistsByDocumentPolicy,
            PasswordHasher passwordHasher,
            UnitOfWork unitOfWork
    ) {
        return new CreateCustomerUseCaseAdapter(
                customerRepository,
                credentialRepository,
                checkCustomerAlreadyExistsByEmailPolicy,
                checkCustomerAlreadyExistsByDocumentPolicy,
                passwordHasher,
                unitOfWork
        );
    }

    @Bean
    public ListCustomerUseCase listCustomerUseCase(
            CustomerRepository customerRepository
    ) {
        return new ListCustomerUseCaseAdapter(customerRepository);
    }

    @Bean
    public FindByIdCustomerUseCase findByIdCustomerUseCase(
            CustomerRepository customerRepository
    ) {
        return new FindByIdCustomerUseCaseAdapter(customerRepository);
    }
}
