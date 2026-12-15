package br.com.anderson17ads.brazilbank.application.usecase.customer.findById;

import br.com.anderson17ads.brazilbank.application.command.customer.FindByIdCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAccessPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FindByIdCustomerUseCaseAdapterTest {

    @Mock
    private CustomerRepository customerRepository;

    private FindByIdCustomerUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new FindByIdCustomerUseCaseAdapter(new CheckCustomerAccessPolicy(), customerRepository);
    }

    @Test
    void shouldReturnCustomerWhenIdExists() {
        // given
        UUID id = UUID.randomUUID();
        Customer customer = new Customer(
                "Maria Silva",
                Email.of("maria.silva@example.com"),
                Document.of("52998224725"),
                "11987654321",
                LocalDate.of(1990, 5, 15)
        );
        when(customerRepository.findById(id)).thenReturn(Optional.of(customer));

        // when
        Customer result = useCase.execute(new FindByIdCustomerCommand(id, id));

        // then
        assertThat(result).isSameAs(customer);
    }

    @Test
    void shouldThrowCustomerNotFoundExceptionWhenIdDoesNotExist() {
        // given
        UUID id = UUID.randomUUID();
        when(customerRepository.findById(id)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new FindByIdCustomerCommand(id, id)))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessage(String.format("Customer %s not found", id));
    }

    @Test
    void shouldAnswerAsIfTheCustomerDidNotExistWhenItIsSomeoneElse() {
        // given
        UUID id = UUID.randomUUID();

        // when / then
        assertThatThrownBy(() -> useCase.execute(new FindByIdCustomerCommand(UUID.randomUUID(), id)))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessage(String.format("Customer %s not found", id));
        verifyNoInteractions(customerRepository);
    }
}
