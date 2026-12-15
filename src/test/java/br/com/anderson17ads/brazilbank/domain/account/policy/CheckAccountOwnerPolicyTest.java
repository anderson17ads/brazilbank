package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckAccountOwnerPolicyTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private CheckAccountOwnerPolicy policy;

    @Test
    void shouldPassWhenAccountBelongsToTheCustomer() {
        // given
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(true);

        // when / then
        assertThatCode(() -> policy.validate(ACCOUNT_ID, CUSTOMER_ID)).doesNotThrowAnyException();
    }

    @Test
    void shouldReportTheAccountAsNotFoundWhenItDoesNotBelongToTheCustomer() {
        // given
        when(accountRepository.existsByIdAndCustomerId(ACCOUNT_ID, CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> policy.validate(ACCOUNT_ID, CUSTOMER_ID))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage(String.format("Account %s not found", ACCOUNT_ID));
    }
}
