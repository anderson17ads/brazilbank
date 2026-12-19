package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.listeners.TransferNotificationListener;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.data.SpanData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * A transfer and the sending of its event happen seconds apart, in different threads: the trace crosses the outbox.
 */
class TransferTracingIntegrationTest extends IntegrationTest {

    private static final String SEND_SPAN = "outbox transfer.completed";

    @Autowired
    private CreateTransferUseCase createTransferUseCase;

    @Autowired
    private PublishOutboxMessagesUseCase publishOutboxMessagesUseCase;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private InMemorySpanExporter spanExporter;

    @Autowired
    private AmqpAdmin amqpAdmin;

    private UUID customer;
    private UUID source;
    private UUID target;

    @BeforeEach
    void setUp() {
        amqpAdmin.purgeQueue(TransferNotificationListener.QUEUE);
        spanExporter.reset();
        customer = givenCustomer();
        source = givenAccount(customer, "100.00");
        target = givenAccount(customer, "0.00");
    }

    @Test
    void shouldSendTheEventInsideTheTraceOfTheTransfer() {
        // given: the transfer is made inside a traced request
        Span request = openTelemetry.getTracer("test").spanBuilder("POST /transfers").startSpan();
        try (Scope ignored = request.makeCurrent()) {
            transfer();
        } finally {
            request.end();
        }
        String traceId = request.getSpanContext().getTraceId();
        String recorded = jdbcTemplate.queryForObject("SELECT trace_parent FROM outbox_events", String.class);
        assertThat(recorded).startsWith("00-" + traceId + "-" + request.getSpanContext().getSpanId() + "-");

        // when: the event is sent later, outside the request
        publishOutboxMessagesUseCase.execute();

        // then
        SpanData send = sendSpan();
        assertThat(send.getTraceId()).isEqualTo(traceId);
        assertThat(send.getParentSpanId()).isEqualTo(request.getSpanContext().getSpanId());
        awaitNotifications();
    }

    @Test
    void shouldStillDeliverTheEventWhenNothingWasTraced() {
        // given
        transfer();

        // when
        publishOutboxMessagesUseCase.execute();

        // then
        Integer withTrace = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox_events WHERE trace_parent IS NOT NULL", Integer.class
        );
        assertThat(withTrace).isZero();
        assertThat(sendSpan().getParentSpanContext().isValid()).isFalse();
        awaitNotifications();
    }

    private void transfer() {
        createTransferUseCase.execute(
                new CreateTransferCommand(customer, source, target, new BigDecimal("10.00"), UUID.randomUUID())
        );
    }

    private SpanData sendSpan() {
        return spanExporter.getFinishedSpanItems().stream()
                .filter(span -> span.getName().equals(SEND_SPAN))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No span " + SEND_SPAN));
    }

    private void awaitNotifications() {
        await().atMost(Duration.ofSeconds(20)).until(() -> count("notifications") == 2);
    }
}
