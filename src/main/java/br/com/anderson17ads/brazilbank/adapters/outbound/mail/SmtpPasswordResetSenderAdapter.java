package br.com.anderson17ads.brazilbank.adapters.outbound.mail;

import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Duration;

/**
 * Sends the code by e-mail, through SMTP with TLS (application.yml). Called by the scheduler of the e-mails, never
 * during a customer's request: the requests only record that an e-mail is due.
 */
public class SmtpPasswordResetSenderAdapter implements PasswordResetSender {
    private static final Logger log = LoggerFactory.getLogger(SmtpPasswordResetSenderAdapter.class);
    static final String SUBJECT = "Your Brazil Bank password reset code";
    static final String SPAN_NAME = "send password reset e-mail";

    private final JavaMailSender mailSender;
    private final OutboxTracing outboxTracing;
    private final String from;

    public SmtpPasswordResetSenderAdapter(JavaMailSender mailSender, OutboxTracing outboxTracing, String from) {
        this.mailSender = mailSender;
        this.outboxTracing = outboxTracing;
        this.from = from;
    }

    /**
     * The e-mail shows up in the trace of the request that asked for it, in a span of its own; a failure marks the
     * span as an error (OutboxTracing), so the tail sampling keeps it. The e-mail address and the code never go to the
     * log.
     */
    @Override
    public boolean send(Email to, String code, Duration validFor, String traceParent) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to.getValue());
        message.setSubject(SUBJECT);
        message.setText(text(code, validFor));
        try {
            outboxTracing.runInTraceOf(traceParent, SPAN_NAME, () -> mailSender.send(message));
            log.info("Password reset e-mail sent");
            return true;
        } catch (MailException e) {
            // Only the type: the message of a mail error may carry the e-mail address
            log.warn("Password reset e-mail not sent, will retry: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private static String text(String code, Duration validFor) {
        return """
                Your code to choose a new password: %s

                It works once, for the next %d minutes. If you did not ask for it, ignore this e-mail: your password \
                has not changed.

                Brazil Bank will never ask for this code by phone, chat or e-mail.
                """.formatted(code, validFor.toMinutes());
    }
}
