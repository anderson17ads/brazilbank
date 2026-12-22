package br.com.anderson17ads.brazilbank.infrastructure.config.mail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailConfigTest {

    @Test
    void shouldRefuseToStartWhenTheMailPasswordIsMissing() {
        assertThatThrownBy(() -> MailConfig.requirePassword(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_PASSWORD");
    }

    @Test
    void shouldStartWhenTheMailPasswordIsSet() {
        assertThatCode(() -> MailConfig.requirePassword("a-password")).doesNotThrowAnyException();
    }
}
