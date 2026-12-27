package br.com.anderson17ads.brazilbank.infrastructure.config.mail;

import br.com.anderson17ads.brazilbank.adapters.outbound.mail.SmtpPasswordResetSenderAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * E-mails to customers (today, the password reset code), sent through SMTP, only with TLS. They leave from the
 * scheduler of the e-mails (PasswordResetEmailScheduler), never during a customer's request.
 */
@Configuration
public class MailConfig {

    @Bean
    public PasswordResetSender passwordResetSender(
            JavaMailSender mailSender,
            OutboxTracing outboxTracing,
            @Value("${mail.from}") String from,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${spring.mail.properties.mail.smtp.starttls.required:false}") boolean startTlsRequired,
            @Value("${spring.mail.ssl.bundle:}") String sslBundle
    ) {
        requirePassword(mailPassword);
        requireTls(startTlsRequired, sslBundle);
        return new SmtpPasswordResetSenderAdapter(mailSender, outboxTracing, from);
    }

    /**
     * No default value, as with JWT_SECRET: it would be public in the repository. Without it, the application would
     * start and every code would fail to leave, in silence.
     */
    static void requirePassword(String mailPassword) {
        if (mailPassword.isBlank()) {
            throw new IllegalStateException("Set MAIL_PASSWORD (environment or .env file). See README.");
        }
    }

    /**
     * The e-mail carries the code, and the login carries the API's password: without TLS, both cross the network in
     * plain text. Without the bundle, the certificate would be checked against no authority of ours (and a server
     * pretending to be ours would receive them).
     */
    static void requireTls(boolean startTlsRequired, String sslBundle) {
        if (!startTlsRequired || sslBundle.isBlank()) {
            throw new IllegalStateException("E-mails only leave through TLS: set "
                    + "spring.mail.properties.mail.smtp.starttls.required=true and spring.mail.ssl.bundle "
                    + "(see application.yml)");
        }
    }
}
