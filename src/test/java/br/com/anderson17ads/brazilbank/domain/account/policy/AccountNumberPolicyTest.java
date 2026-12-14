package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountNumberPolicyTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountNumberPolicy policy;

    @Test
    void shouldUseTheNextSequenceValueWhenGenerating() {
        // given
        when(accountRepository.nextAccountNumber()).thenReturn(95L);

        // when
        AccountNumber number = policy.generate();

        // then
        assertThat(number).isEqualTo(AccountNumber.fromSequence(95L));
    }
}
