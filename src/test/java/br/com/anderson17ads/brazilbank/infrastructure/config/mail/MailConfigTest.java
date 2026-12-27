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

    @Test
    void shouldRefuseToStartWhenTlsIsNotRequired() {
        assertThatThrownBy(() -> MailConfig.requireTls(false, "mail"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("starttls.required=true");
    }

    @Test
    void shouldRefuseToStartWhenTheCertificateIsCheckedAgainstNoAuthority() {
        assertThatThrownBy(() -> MailConfig.requireTls(true, ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("spring.mail.ssl.bundle");
    }

    @Test
    void shouldStartWhenTlsIsRequiredWithTheBundle() {
        assertThatCode(() -> MailConfig.requireTls(true, "mail")).doesNotThrowAnyException();
    }
}
