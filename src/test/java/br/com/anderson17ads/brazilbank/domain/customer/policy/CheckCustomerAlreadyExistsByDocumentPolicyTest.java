package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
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
class CheckCustomerAlreadyExistsByDocumentPolicyTest {

    private static final Document DOCUMENT = Document.of("52998224725");

    @Mock
    private CustomerRepository customerRepository;

    private CheckCustomerAlreadyExistsByDocumentPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new CheckCustomerAlreadyExistsByDocumentPolicy(customerRepository);
    }

    @Test
    void shouldPassWhenDocumentIsNotRegistered() {
        // given
        when(customerRepository.existsByDocument(DOCUMENT)).thenReturn(false);

        // when / then
        assertThatCode(() -> policy.validate(DOCUMENT)).doesNotThrowAnyException();
    }

    @Test
    void shouldThrowExceptionWhenDocumentIsAlreadyRegistered() {
        // given
        when(customerRepository.existsByDocument(DOCUMENT)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> policy.validate(DOCUMENT))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer with document ***.982.247-** already exists");
    }
}
