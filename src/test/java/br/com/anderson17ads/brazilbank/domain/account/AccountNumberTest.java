package br.com.anderson17ads.brazilbank.domain.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountNumberTest {

    // 7992739871 is the classic Luhn example (check digit 3); 95 sums to a multiple of ten (check digit 0)
    @ParameterizedTest
    @CsvSource({
            "1, 0000000001-8",
            "95, 0000000095-0",
            "7992739871, 7992739871-3"
    })
    void shouldPadToTenDigitsAndAppendLuhnCheckDigitWhenCreatedFromSequence(long sequence, String expected) {
        assertThat(AccountNumber.fromSequence(sequence).getValue()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(longs = {-1L, 0L, 10_000_000_000L})
    void shouldThrowExceptionWhenSequenceDoesNotFitTheFormat(long sequence) {
        assertThatThrownBy(() -> AccountNumber.fromSequence(sequence))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be between 1 and 9999999999");
    }

    @Test
    void shouldKeepTheOldFormatWhenRestoringAnExistingNumber() {
        assertThat(AccountNumber.restore("f9ddb9ca-c").getValue()).isEqualTo("f9ddb9ca-c");
    }

    @Test
    void shouldThrowExceptionWhenRestoringWithoutValue() {
        assertThatThrownBy(() -> AccountNumber.restore(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldBeEqualWhenValuesAreTheSame() {
        // given
        AccountNumber created = AccountNumber.fromSequence(1);
        AccountNumber restored = AccountNumber.restore("0000000001-8");

        // then
        assertThat(created).isEqualTo(restored).hasSameHashCodeAs(restored).hasToString("0000000001-8");
        assertThat(created).isNotEqualTo(AccountNumber.fromSequence(2));
    }
}
