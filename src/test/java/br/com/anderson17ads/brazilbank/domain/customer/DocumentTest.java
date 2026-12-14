package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentTest {

    private static final String CPF = "52998224725";

    @ParameterizedTest
    @ValueSource(strings = {CPF, "529.982.247-25", "  529.982.247-25  "})
    void shouldBeTheSameDocumentWhenOnlyPunctuationOrSpacesDiffer(String value) {
        // when
        Document document = Document.of(value);

        // then
        assertThat(document.getValue()).isEqualTo(CPF);
        assertThat(document).isEqualTo(Document.of(CPF)).hasSameHashCodeAs(Document.of(CPF));
    }

    // 98765432100 and 10000000108 cover the remainders that turn into check digit zero
    @ParameterizedTest
    @ValueSource(strings = {"12345678909", "11144477735", "98765432100", "10000000108"})
    void shouldAcceptValidCheckDigits(String value) {
        assertThat(Document.of(value).getValue()).isEqualTo(value);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldThrowExceptionWhenValueIsBlank(String value) {
        assertThatThrownBy(() -> Document.of(value))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer document is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "52998224735", "52998224724", "25998224725",
            "11111111111", "00000000000",
            "654321", "529982247250", "5299822472a", "529.982.24725", "529-982-247.25"
    })
    void shouldThrowExceptionWhenValueIsNotAValidCpf(String value) {
        assertThatThrownBy(() -> Document.of(value))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer document must be a valid CPF");
    }

    @Test
    void shouldNotExposeTheNumberWhenConvertedToText() {
        assertThat(Document.of(CPF)).hasToString("***.982.247-**");
        assertThat(Document.restore("654321")).hasToString("***");
    }

    @Test
    void shouldKeepValueAsStoredWhenRestoring() {
        assertThat(Document.restore("654321").getValue()).isEqualTo("654321");
    }

    @Test
    void shouldThrowExceptionWhenRestoringWithoutValue() {
        assertThatThrownBy(() -> Document.restore(null)).isInstanceOf(NullPointerException.class);
    }
}
