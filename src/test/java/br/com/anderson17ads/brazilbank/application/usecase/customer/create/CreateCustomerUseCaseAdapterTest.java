package br.com.anderson17ads.brazilbank.application.usecase.customer.create;

import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerFactory;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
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

    private static final CreateCustomerCommand COMMAND = new CreateCustomerCommand(
            "Maria Silva",
            "maria.silva@example.com",
            "654321",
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
                new CustomerFactory(),
                new CheckCustomerAlreadyExistsByEmailPolicy(customerRepository)
        );
    }

    @Test
    void shouldSaveCustomerWithCreationDateWhenEmailIsNotRegistered() {
        // given
        when(customerRepository.existsByEmail(COMMAND.getEmail())).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Customer result = useCase.execute(COMMAND);

        // then
        ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(saved.capture());

        assertThat(saved.getValue().getName()).isEqualTo(COMMAND.getName());
        assertThat(saved.getValue().getEmail()).isEqualTo(COMMAND.getEmail());
        assertThat(saved.getValue().getBirthDate()).isEqualTo(COMMAND.getBirthDate());
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
        assertThat(result).isSameAs(saved.getValue());
    }

    @Test
    void shouldNotSaveCustomerWhenEmailIsAlreadyRegistered() {
        // given
        when(customerRepository.existsByEmail(COMMAND.getEmail())).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND))
                .isInstanceOf(CustomerAlreadyExistsException.class);

        verify(customerRepository, never()).save(any());
    }
}
