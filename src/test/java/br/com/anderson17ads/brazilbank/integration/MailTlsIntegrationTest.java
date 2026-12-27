package br.com.anderson17ads.brazilbank.integration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The e-mails leave only through TLS, to the mail server whose certificate the "mail" bundle trusts: the settings of
 * the API (application.yml) are tried against servers that do not meet them.
 */
class MailTlsIntegrationTest extends IntegrationTest {

    /**
     * A mail server that does not offer STARTTLS, as an old one, or a network that removes the offer from the answer.
     */
    private static final GenericContainer<?> WITHOUT_TLS =
            new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.35.1"))
                    .withEnv("MP_SMTP_AUTH", MailpitContainer.USERNAME + ":" + MailpitContainer.PASSWORD)
                    .withEnv("MP_SMTP_AUTH_ALLOW_INSECURE", "true")
                    .withExposedPorts(MailpitContainer.SMTP_PORT, MailpitContainer.HTTP_PORT)
                    .waitingFor(Wait.forHttp("/livez").forPort(MailpitContainer.HTTP_PORT));

    @Autowired
    private JavaMailSenderImpl mailSender;

    @BeforeAll
    static void startServerWithoutTls() {
        WITHOUT_TLS.start();
    }

    @AfterAll
    static void stopServerWithoutTls() {
        WITHOUT_TLS.stop();
    }

    @Test
    void shouldSendThroughTlsToTheServerItTrusts() {
        assertThatCode(() -> mailSender.send(message())).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseToSendWhenTheServerDoesNotOfferTls() {
        // given the settings of the API, against a server without STARTTLS
        JavaMailSenderImpl sender = copyOfTheApiSender(mailSender.getJavaMailProperties());
        sender.setHost(WITHOUT_TLS.getHost());
        sender.setPort(WITHOUT_TLS.getMappedPort(MailpitContainer.SMTP_PORT));

        // when / then: neither the password nor the code leaves in plain text
        assertThatThrownBy(() -> sender.send(message())).isInstanceOf(MailException.class)
                .hasStackTraceContaining("STARTTLS");
    }

    @Test
    void shouldRefuseToSendWhenTheCertificateIsNotSignedByTheAuthorityItTrusts() {
        // given the settings of the API, trusting only the authorities that come with Java (as without the bundle),
        // which never signed the certificate of this server: as a server pretending to be ours
        Properties withoutBundle = new Properties();
        withoutBundle.putAll(mailSender.getJavaMailProperties());
        withoutBundle.remove("mail.smtp.ssl.socketFactory");
        JavaMailSenderImpl sender = copyOfTheApiSender(withoutBundle);

        // when / then
        assertThatThrownBy(() -> sender.send(message())).isInstanceOf(MailException.class)
                .hasStackTraceContaining("PKIX path building failed");
    }

    private JavaMailSenderImpl copyOfTheApiSender(Properties properties) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(mailSender.getHost());
        sender.setPort(mailSender.getPort());
        sender.setUsername(mailSender.getUsername());
        sender.setPassword(mailSender.getPassword());
        sender.setJavaMailProperties(properties);
        return sender;
    }

    private static SimpleMailMessage message() {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("no-reply@brazilbank.local");
        message.setTo("maria.silva@example.com");
        message.setSubject("TLS check");
        message.setText("Only through TLS");
        return message;
    }
}
