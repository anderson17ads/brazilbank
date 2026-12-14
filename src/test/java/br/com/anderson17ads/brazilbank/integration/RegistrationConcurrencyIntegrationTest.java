package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.account.exception.MaxAccountsPerCustomerExceededException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class RegistrationConcurrencyIntegrationTest extends IntegrationTest {

    private static final String CPF = "98765432100";
    private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 5, 15);

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Autowired
    private CustomerRepository customerRepository;

    @Test
    void shouldRegisterOnlyOnceWhenTheSameCpfIsSentSimultaneously() throws Exception {
        // when: same CPF, with and without punctuation, each request with its own e-mail
        List<Object> results = Simultaneously.run(20, i -> () -> createCustomerUseCase.execute(new CreateCustomerCommand(
                "Maria Silva", "maria" + i + "@example.com", i % 2 == 0 ? CPF : "987.654.321-00", "11987654321", BIRTH_DATE, PASSWORD
        )));

        // then
        assertThat(results).filteredOn(Customer.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(CustomerAlreadyExistsException.class::isInstance).hasSize(19);
        assertThat(count("customers")).isEqualTo(1);
        assertThat(count("credentials")).isEqualTo(1);
    }

    /**
     * Saves straight through the repository, skipping the policies: this is what happens to the request
     * that loses a race and is refused only by the database.
     */
    @Test
    void shouldTranslateDatabaseRefusalWithoutLoggingPersonalData(CapturedOutput output) {
        // given
        customerRepository.save(customer("maria@example.com", CPF));

        // when / then
        assertThatThrownBy(() -> customerRepository.save(customer("other@example.com", CPF)))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer with document ***.654.321-** already exists");
        assertThatThrownBy(() -> customerRepository.save(customer("maria@example.com", "52998224725")))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer maria@example.com already exists");

        assertThat(output)
                .contains("customers_document_unique", "customers_email_unique")
                .doesNotContain(CPF, "maria@example.com");
    }

    @Test
    void shouldRespectTheLimitWhenAccountsAreOpenedSimultaneously() throws Exception {
        // given
        UUID customerId = givenCustomer();

        // when
        List<Object> results = Simultaneously.run(10, i -> () -> givenAccount(customerId, "0.00"));

        // then
        assertThat(results).filteredOn(UUID.class::isInstance).hasSize(3);
        assertThat(results).filteredOn(MaxAccountsPerCustomerExceededException.class::isInstance).hasSize(7);
    }

    private static Customer customer(String email, String cpf) {
        return new Customer("Maria Silva", Email.of(email), Document.of(cpf), "11987654321", BIRTH_DATE);
    }
}
