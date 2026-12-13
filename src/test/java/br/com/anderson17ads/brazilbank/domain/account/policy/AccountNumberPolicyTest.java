package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountNumberPolicyTest {

    @Mock
    private AccountRepository accountRepository;

    private AccountNumberPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new AccountNumberPolicy(accountRepository);
    }

    @Test
    void shouldPadSequenceToTenDigitsAndAppendCheckDigitWhenGenerating() {
        // given
        when(accountRepository.nextAccountNumber()).thenReturn(1L);

        // when
        String number = policy.generate();

        // then
        assertThat(number).isEqualTo("0000000001-8");
    }

    @Test
    void shouldUseLuhnCheckDigitWhenGenerating() {
        // given: 7992739871 is the classic Luhn example, whose check digit is 3
        when(accountRepository.nextAccountNumber()).thenReturn(7992739871L);

        // when
        String number = policy.generate();

        // then
        assertThat(number).isEqualTo("7992739871-3");
    }

    @Test
    void shouldGenerateCheckDigitZeroWhenSumIsMultipleOfTen() {
        // given: 5 doubled is 10 -> 1, plus 9 = 10, so no complement is needed
        when(accountRepository.nextAccountNumber()).thenReturn(95L);

        // when
        String number = policy.generate();

        // then
        assertThat(number).isEqualTo("0000000095-0");
    }
}
