package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.MaxAccountsPerCustomerExceededException;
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
class MaxAccountsPerCustomerPolicyTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    private MaxAccountsPerCustomerPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new MaxAccountsPerCustomerPolicy(accountRepository);
    }

    @Test
    void shouldPassWhenCustomerHasNoAccounts() {
        // given
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(0L);

        // when / then
        assertThatCode(() -> policy.validate(CUSTOMER_ID)).doesNotThrowAnyException();
    }

    @Test
    void shouldPassWhenCustomerIsOneAccountBelowTheLimit() {
        // given
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(2L);

        // when / then
        assertThatCode(() -> policy.validate(CUSTOMER_ID)).doesNotThrowAnyException();
    }

    @Test
    void shouldThrowExceptionWhenCustomerAlreadyHasTheMaximumNumberOfAccounts() {
        // given
        when(accountRepository.countOpenByCustomerId(CUSTOMER_ID)).thenReturn(3L);

        // when / then
        assertThatThrownBy(() -> policy.validate(CUSTOMER_ID))
                .isInstanceOf(MaxAccountsPerCustomerExceededException.class)
                .hasMessage(String.format("Customer %s already has 3 accounts (limit is 3)", CUSTOMER_ID));
    }
}
