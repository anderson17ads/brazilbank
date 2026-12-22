package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperatorSecurityConfigTest {

    private static final String PASSWORD = "0123456789abcdef";

    @ParameterizedTest
    @ValueSource(strings = {"", "                ", "0123456789abcde"})
    void shouldRefuseToStartWhenThePasswordIsMissingOrShort(String password) {
        assertThatThrownBy(() -> OperatorSecurityConfig.operator("operator", password))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Set JOBS_OPERATOR_PASSWORD");
    }

    @Test
    void shouldKeepOnlyTheHashOfThePassword() {
        // when
        UserDetails operator = OperatorSecurityConfig.operator("operator", PASSWORD).loadUserByUsername("operator");

        // then
        assertThat(operator.getPassword()).doesNotContain(PASSWORD).startsWith("{bcrypt}");
        assertThat(PasswordEncoderFactories.createDelegatingPasswordEncoder().matches(PASSWORD, operator.getPassword()))
                .isTrue();
        assertThat(operator.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_OPERATOR");
    }
}
