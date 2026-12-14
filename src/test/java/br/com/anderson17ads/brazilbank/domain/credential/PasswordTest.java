package br.com.anderson17ads.brazilbank.domain.credential;

import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordTest {

    @Test
    void shouldKeepThePasswordExactlyAsTyped() {
        assertThat(Password.of(" Abc 123 ").getValue()).isEqualTo(" Abc 123 ");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "        "})
    void shouldThrowExceptionWhenPasswordIsMissing(String value) {
        assertThatThrownBy(() -> Password.of(value))
                .isInstanceOf(InvalidPasswordException.class)
                .hasMessage("Password is required");
    }

    @Test
    void shouldRequireAtLeastEightCharacters() {
        assertThat(Password.of("12345678")).isNotNull();
        assertThatThrownBy(() -> Password.of("1234567"))
                .isInstanceOf(InvalidPasswordException.class)
                .hasMessage("Password must have at least 8 characters");
    }

    @Test
    void shouldCountTheMaximumInBytesBecauseAccentsTakeMoreThanOne() {
        assertThat(Password.of(repeat("a", 72))).isNotNull();
        assertThatThrownBy(() -> Password.of(repeat("a", 73))).isInstanceOf(InvalidPasswordException.class);
        assertThatThrownBy(() -> Password.of(repeat("\u00e7", 37)))
                .isInstanceOf(InvalidPasswordException.class)
                .hasMessage("Password must have at most 72 bytes");
    }

    @Test
    void shouldNotRevealThePasswordWhenConvertedToText() {
        assertThat(Password.of("my-password-123")).hasToString("***");
    }

    private static String repeat(String text, int times) {
        return String.join("", Collections.nCopies(times, text));
    }
}
