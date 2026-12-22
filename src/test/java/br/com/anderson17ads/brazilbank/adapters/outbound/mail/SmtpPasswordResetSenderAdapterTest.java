package br.com.anderson17ads.brazilbank.adapters.outbound.mail;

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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SmtpPasswordResetSenderAdapterTest {

    private static final Email TO = Email.of("maria.silva@example.com");
    private static final String FROM = "Brazil Bank <no-reply@brazilbank.local>";
    private static final String CODE = "04817263";

    @Mock
    private JavaMailSender mailSender;

    @Test
    void shouldSendTheCodeToTheCustomerOnAnotherThread() {
        // given
        List<Runnable> queued = new ArrayList<>();
        SmtpPasswordResetSenderAdapter sender = sender(queued::add);

        // when
        sender.send(TO, CODE, Duration.ofMinutes(15));

        // then: nothing is sent while the request is answered
        verifyNoInteractions(mailSender);
        queued.forEach(Runnable::run);
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly("maria.silva@example.com");
        assertThat(message.getValue().getFrom()).isEqualTo(FROM);
        assertThat(message.getValue().getSubject()).isEqualTo(SmtpPasswordResetSenderAdapter.SUBJECT);
        assertThat(message.getValue().getText()).contains(CODE).contains("15 minutes");
    }

    @Test
    void shouldNeverLogTheAddressNorTheCodeWhenTheMailServerFails(CapturedOutput output) {
        // given
        doThrow(new MailSendException("Invalid Addresses: maria.silva@example.com"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        // when
        sender(Runnable::run).send(TO, CODE, Duration.ofMinutes(15));

        // then
        assertThat(output).contains("Password reset e-mail not sent: MailSendException")
                .doesNotContain("maria.silva").doesNotContain(CODE);
    }

    @Test
    void shouldDropTheMessageInsteadOfFailingWhenTooManyAreWaiting(CapturedOutput output) {
        // given
        Executor full = task -> {
            throw new RejectedExecutionException("queue full");
        };

        // when / then: the request is answered as usual; the customer asks again
        assertThatCode(() -> sender(full).send(TO, CODE, Duration.ofMinutes(15))).doesNotThrowAnyException();
        assertThat(output).contains("Password reset e-mail dropped");
    }

    private SmtpPasswordResetSenderAdapter sender(Executor executor) {
        return new SmtpPasswordResetSenderAdapter(mailSender, executor, OpenTelemetry.noop(), FROM);
    }
}
