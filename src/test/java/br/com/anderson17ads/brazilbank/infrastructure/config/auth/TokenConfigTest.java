package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenConfigTest {

    private final TokenConfig config = new TokenConfig();

    @ParameterizedTest
    @ValueSource(strings = {"", "1234567890123456789012345678901"})
    void shouldRefuseToStartWhenSecretIsMissingOrShort(String secret) {
        assertThatThrownBy(() -> config.tokenSigningKey(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Set JWT_SECRET");
    }

    @Test
    void shouldAcceptSecretWithThirtyTwoCharacters() {
        assertThat(config.tokenSigningKey("12345678901234567890123456789012")).isNotNull();
    }
}
