package br.com.anderson17ads.brazilbank.domain.account.policy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AccountNumberPolicyTest {

    private final AccountNumberPolicy policy = new AccountNumberPolicy();

    @Test
    void shouldGenerateNumberWithTenCharactersWhenCalled() {
        // when
        String number = policy.generate();

        // then
        assertThat(number).hasSize(10);
    }

    @Test
    void shouldGenerateDifferentNumbersWhenCalledTwice() {
        // when
        String first = policy.generate();
        String second = policy.generate();

        // then
        assertThat(first).isNotEqualTo(second);
    }
}
