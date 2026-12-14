package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckCustomerAlreadyExistsByEmailPolicyTest {

    private static final Email EMAIL = Email.of("maria.silva@example.com");

    @Mock
    private CustomerRepository customerRepository;

    private CheckCustomerAlreadyExistsByEmailPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new CheckCustomerAlreadyExistsByEmailPolicy(customerRepository);
    }

    @Test
    void shouldPassWhenEmailIsNotRegistered() {
        // given
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(false);

        // when / then
        assertThatCode(() -> policy.validate(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void shouldThrowExceptionWhenEmailIsAlreadyRegistered() {
        // given
        when(customerRepository.existsByEmail(EMAIL)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> policy.validate(EMAIL))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer maria.silva@example.com already exists");
    }
}
