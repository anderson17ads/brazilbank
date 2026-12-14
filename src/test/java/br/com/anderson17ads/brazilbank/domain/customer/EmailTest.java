package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTest {

    private static final String ADDRESS = "maria.silva@example.com";

    @ParameterizedTest
    @ValueSource(strings = {ADDRESS, "Maria.Silva@Example.COM", "  maria.silva@example.com  "})
    void shouldBeTheSameEmailWhenOnlyCaseOrSurroundingSpacesDiffer(String value) {
        // when
        Email email = Email.of(value);

        // then
        assertThat(email.getValue()).isEqualTo(ADDRESS);
        assertThat(email).isEqualTo(Email.of(ADDRESS)).hasSameHashCodeAs(Email.of(ADDRESS)).hasToString(ADDRESS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"maria+bank@example.com", "m@example.com.br", "maria_silva-1@my-company.io"})
    void shouldAcceptCommonFormats(String value) {
        assertThat(Email.of(value).getValue()).isEqualTo(value);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldThrowExceptionWhenValueIsBlank(String value) {
        assertThatThrownBy(() -> Email.of(value))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer email is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "maria", "maria@", "@example.com", "maria@example", "maria@@example.com",
            "maria silva@example.com", "maria@example..com", "maria@example.com."
    })
    void shouldThrowExceptionWhenFormatIsInvalid(String value) {
        assertThatThrownBy(() -> Email.of(value))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer email is invalid");
    }

    @Test
    void shouldThrowExceptionWhenValueIsTooLong() {
        // given
        String domain = "@example.com";
        String longestLocalPart = String.join("", Collections.nCopies(254 - domain.length(), "a"));

        // then
        assertThat(Email.of(longestLocalPart + domain).getValue()).hasSize(254);
        assertThatThrownBy(() -> Email.of("a" + longestLocalPart + domain))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer email is invalid");
    }

    @Test
    void shouldKeepValueAsStoredWhenRestoring() {
        assertThat(Email.restore("old-format").getValue()).isEqualTo("old-format");
    }

    @Test
    void shouldThrowExceptionWhenRestoringWithoutValue() {
        assertThatThrownBy(() -> Email.restore(null)).isInstanceOf(NullPointerException.class);
    }
}
