package br.com.anderson17ads.brazilbank.application.usecase.customer.list;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerFactory;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListCustomerUseCaseAdapterTest {

    @Mock
    private CustomerRepository customerRepository;

    @Test
    void shouldReturnAllCustomersWhenCalled() {
        // given
        Customer customer = new CustomerFactory().create(
                "Maria Silva", "maria.silva@example.com", "654321", "11987654321", LocalDate.of(1990, 5, 15)
        );
        when(customerRepository.findAll()).thenReturn(Collections.singletonList(customer));

        // when
        List<Customer> result = new ListCustomerUseCaseAdapter(customerRepository).execute();

        // then
        assertThat(result).containsExactly(customer);
    }

    @Test
    void shouldReturnEmptyListWhenThereAreNoCustomers() {
        // given
        when(customerRepository.findAll()).thenReturn(Collections.<Customer>emptyList());

        // when
        List<Customer> result = new ListCustomerUseCaseAdapter(customerRepository).execute();

        // then
        assertThat(result).isEmpty();
    }
}
