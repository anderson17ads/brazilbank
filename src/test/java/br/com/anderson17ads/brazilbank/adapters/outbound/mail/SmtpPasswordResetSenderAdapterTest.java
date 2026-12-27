package br.com.anderson17ads.brazilbank.adapters.outbound.mail;

import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import io.opentelemetry.api.OpenTelemetry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SmtpPasswordResetSenderAdapterTest {

    private static final Email TO = Email.of("maria.silva@example.com");
    private static final String FROM = "Brazil Bank <no-reply@brazilbank.local>";
    private static final String CODE = "04817263";

    @Mock
    private JavaMailSender mailSender;

    @Test
    void shouldSendTheCodeToTheCustomer() {
        // when
        boolean sent = sender().send(TO, CODE, Duration.ofMinutes(15), null);

        // then
        assertThat(sent).isTrue();
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly("maria.silva@example.com");
        assertThat(message.getValue().getFrom()).isEqualTo(FROM);
        assertThat(message.getValue().getSubject()).isEqualTo(SmtpPasswordResetSenderAdapter.SUBJECT);
        assertThat(message.getValue().getText()).contains(CODE).contains("15 minutes");
    }

    @Test
    void shouldTellTheMailServerRefusedItAndNeverLogTheAddressNorTheCode(CapturedOutput output) {
        // given
        doThrow(new MailSendException("Invalid Addresses: maria.silva@example.com"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        // when
        boolean sent = sender().send(TO, CODE, Duration.ofMinutes(15), null);

        // then: tried again later, by the scheduler
        assertThat(sent).isFalse();
        assertThat(output).contains("Password reset e-mail not sent, will retry: MailSendException")
                .doesNotContain("maria.silva").doesNotContain(CODE);
    }

    private SmtpPasswordResetSenderAdapter sender() {
        return new SmtpPasswordResetSenderAdapter(mailSender, new OutboxTracing(OpenTelemetry.noop()), FROM);
    }
}
