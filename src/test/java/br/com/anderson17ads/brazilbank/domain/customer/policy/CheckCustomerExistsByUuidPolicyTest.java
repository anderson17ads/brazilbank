package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckCustomerExistsByUuidPolicyTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private CustomerRepository customerRepository;

    private CheckCustomerExistsByUuidPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new CheckCustomerExistsByUuidPolicy(customerRepository);
    }

    @Test
    void shouldPassWhenCustomerExists() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(true);

        // when / then
        assertThatCode(() -> policy.validate(CUSTOMER_ID)).doesNotThrowAnyException();
    }

    @Test
    void shouldThrowCustomerNotFoundExceptionWhenCustomerDoesNotExist() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> policy.validate(CUSTOMER_ID))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessage(String.format("Customer %s not found", CUSTOMER_ID));
    }
}
