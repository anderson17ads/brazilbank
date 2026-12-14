package br.com.anderson17ads.brazilbank.application.usecase.customer.create;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByDocumentPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAlreadyExistsByEmailPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateCustomerUseCaseAdapterTest {

    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final Document DOCUMENT = Document.of("52998224725");
    private static final CreateCustomerCommand COMMAND = new CreateCustomerCommand(
            "Maria Silva",
            "maria.silva@example.com",
            "529.982.247-25",
            "11987654321",
            LocalDate.of(1990, 5, 15)
    );

    @Mock
    private CustomerRepository customerRepository;

    private CreateCustomerUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new CreateCustomerUseCaseAdapter(
                customerRepository,
                new CheckCustomerAlreadyExistsByEmailPolicy(customerRepository),
                new CheckCustomerAlreadyExistsByDocumentPolicy(customerRepository)
        );
    }

    @Test
    void shouldSaveCustomerWithCreationDateWhenEmailIsNotRegistered() {
        // given
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Customer result = useCase.execute(COMMAND);

        // then
        ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(saved.capture());

        assertThat(saved.getValue().getName()).isEqualTo(COMMAND.getName());
        assertThat(saved.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(saved.getValue().getDocument()).isEqualTo(DOCUMENT);
        assertThat(saved.getValue().getBirthDate()).isEqualTo(COMMAND.getBirthDate());
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
        assertThat(result).isSameAs(saved.getValue());
    }

    @Test
    void shouldNotSaveCustomerWhenEmailIsAlreadyRegistered() {
        // given
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(CustomerAlreadyExistsException.class);

        verify(customerRepository, never()).save(any());
    }

    @Test
    void shouldFindRegisteredEmailWhenOnlyCaseDiffers() {
        // given
        CreateCustomerCommand command = commandWith("Maria.Silva@Example.com", COMMAND.getDocument());
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(CustomerAlreadyExistsException.class);

        verify(customerRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveCustomerWhenEmailIsInvalid() {
        // given
        CreateCustomerCommand command = commandWith("maria.silva", COMMAND.getDocument());

        // when / then
        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer email is invalid");

        verify(customerRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveCustomerWhenDocumentIsAlreadyRegistered() {
        // given
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(customerRepository.existsByDocument(DOCUMENT)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(CustomerAlreadyExistsException.class);

        verify(customerRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveCustomerWhenDocumentIsInvalid() {
        // given
        CreateCustomerCommand command = commandWith(COMMAND.getEmail(), "654321");

        // when / then
        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer document must be a valid CPF");

        verify(customerRepository, never()).save(any());
    }

    private static CreateCustomerCommand commandWith(String email, String document) {
        return new CreateCustomerCommand(
                COMMAND.getName(), email, document, COMMAND.getPhone(), COMMAND.getBirthDate()
        );
    }
}
