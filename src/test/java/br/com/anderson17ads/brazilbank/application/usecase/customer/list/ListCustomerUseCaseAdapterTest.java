package br.com.anderson17ads.brazilbank.application.usecase.customer.list;

import br.com.anderson17ads.brazilbank.application.command.customer.ListCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListCustomerUseCaseAdapterTest {

    @Mock
    private CustomerRepository customerRepository;

    @Test
    void shouldReturnRequestedPageWhenCalled() {
        // given
        PageResult<Customer> page = new PageResult<>(Collections.<Customer>emptyList(), 2, 10, 25);
        when(customerRepository.findAll(2, 10)).thenReturn(page);

        // when
        PageResult<Customer> result = new ListCustomerUseCaseAdapter(customerRepository).execute(new ListCustomerCommand(2, 10));

        // then
        assertThat(result).isSameAs(page);
    }
}
