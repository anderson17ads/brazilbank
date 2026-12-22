package br.com.anderson17ads.brazilbank.adapters.outbound.mail;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Sends the code by e-mail, on another thread: talking to the mail server takes from milliseconds to seconds, and
 * only customers get a message, so waiting for it would tell who is a customer by the time of the answer.
 * <p>
 * Not through the outbox: the outbox keeps the message in the database until it is sent, and this one carries the
 * code itself. A message lost in a crash costs only a new request.
 */
public class SmtpPasswordResetSenderAdapter implements PasswordResetSender {
    private static final Logger log = LoggerFactory.getLogger(SmtpPasswordResetSenderAdapter.class);
    static final String SUBJECT = "Your Brazil Bank password reset code";
    private static final String INSTRUMENTATION_NAME = "br.com.anderson17ads.brazilbank.mail";

    private final JavaMailSender mailSender;
    private final Executor executor;
    private final Tracer tracer;
    private final String from;

    /**
     * @param executor runs the delivery; the trace of the request goes along (OpenTelemetry), so the e-mail shows up
     *                 in the same trace, in a span of its own. Without the agent, the tracing does nothing
     */
    public SmtpPasswordResetSenderAdapter(
            JavaMailSender mailSender, Executor executor, OpenTelemetry openTelemetry, String from
    ) {
        this.mailSender = mailSender;
        this.executor = Context.taskWrapping(executor);
        this.tracer = openTelemetry.getTracer(INSTRUMENTATION_NAME);
        this.from = from;
    }

    @Override
    public void send(Email to, String code, Duration validFor) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to.getValue());
        message.setSubject(SUBJECT);
        message.setText(text(code, validFor));
        try {
            executor.execute(() -> deliver(message));
        } catch (RejectedExecutionException e) {
            // Too many messages waiting (the mail server is down or slow): the customer asks again later
            log.warn("Password reset e-mail dropped: too many waiting to be sent");
        }
    }

    /**
     * Nobody retries a failure, so it is marked in the span: otherwise the tail sampling could drop the trace as a
     * success. The e-mail address and the code never go to the log.
     */
    private void deliver(SimpleMailMessage message) {
        Span span = tracer.spanBuilder("send password reset e-mail").startSpan();
        try (Scope ignored = span.makeCurrent()) {
            mailSender.send(message);
            log.info("Password reset e-mail sent");
        } catch (MailException e) {
            // Only the type: the message of a mail error may carry the e-mail address
            span.setStatus(StatusCode.ERROR, e.getClass().getSimpleName());
            log.error("Password reset e-mail not sent: {}", e.getClass().getSimpleName());
        } finally {
            span.end();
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
