package br.com.anderson17ads.brazilbank.adapters.outbound.tracing;

import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxTracingTest {

    private InMemorySpanExporter exporter;
    private Tracer tracer;
    private OutboxTracing outboxTracing;

    @BeforeEach
    void setUp() {
        exporter = InMemorySpanExporter.create();
        OpenTelemetry openTelemetry = OpenTelemetrySdk.builder()
                .setTracerProvider(SdkTracerProvider.builder()
                        .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                        .build())
                .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                .build();
        tracer = openTelemetry.getTracer("test");
        outboxTracing = new OutboxTracing(openTelemetry);
    }

    @Test
    void shouldHaveNoTraceParentWhenNothingIsTraced() {
        // when / then
        assertThat(outboxTracing.currentTraceParent()).isNull();
    }

    @Test
    void shouldGiveTheTraceParentOfTheCurrentOperation() {
        // given
        Span request = tracer.spanBuilder("POST /transfers").startSpan();

        // when
        String traceParent;
        try (Scope ignored = request.makeCurrent()) {
            traceParent = outboxTracing.currentTraceParent();
        } finally {
            request.end();
        }

        // then: version - trace id - span id - flags (e.g. sampled)
        SpanContext context = request.getSpanContext();
        assertThat(traceParent).isEqualTo(
                "00-" + context.getTraceId() + "-" + context.getSpanId() + "-" + context.getTraceFlags().asHex()
        );
    }

    @Test
    void shouldSendInsideTheTraceOfTheOperationThatRecordedTheEvent() {
        // given: the event was recorded by a request that ended long ago
        Span request = tracer.spanBuilder("POST /transfers").startSpan();
        String traceParent;
        try (Scope ignored = request.makeCurrent()) {
            traceParent = outboxTracing.currentTraceParent();
        } finally {
            request.end();
        }
        AtomicReference<SpanContext> duringSend = new AtomicReference<>();

        // when: the scheduler, in a trace of its own, sends it
        Span scheduler = tracer.spanBuilder("OutboxScheduler.publishPending").startSpan();
        try (Scope ignored = scheduler.makeCurrent()) {
            outboxTracing.sendInTraceOf(message(traceParent), () -> duringSend.set(Span.current().getSpanContext()));
        } finally {
            scheduler.end();
        }

        // then
        SpanData send = span("outbox transfer.completed");
        assertThat(send.getTraceId()).isEqualTo(request.getSpanContext().getTraceId());
        assertThat(send.getParentSpanId()).isEqualTo(request.getSpanContext().getSpanId());
        assertThat(duringSend.get().getSpanId()).isEqualTo(send.getSpanId());
    }

    @Test
    void shouldStayInTheTraceOfTheSenderWhenTheEventHasNoTrace() {
        // given
        Span scheduler = tracer.spanBuilder("OutboxScheduler.publishPending").startSpan();

        // when
        try (Scope ignored = scheduler.makeCurrent()) {
            outboxTracing.sendInTraceOf(message(null), () -> { });
        } finally {
            scheduler.end();
        }

        // then
        assertThat(span("outbox transfer.completed").getParentSpanId()).isEqualTo(scheduler.getSpanContext().getSpanId());
    }

    @Test
    void shouldIgnoreATraceParentThatCannotBeRead() {
        // when
        outboxTracing.sendInTraceOf(message("not-a-trace-parent"), () -> { });

        // then: a trace of its own, and the message is still sent
        assertThat(span("outbox transfer.completed").getParentSpanContext().isValid()).isFalse();
    }

    @Test
    void shouldMarkTheSpanAsFailedWhenSendingFails() {
        // when / then
        assertThatThrownBy(() -> outboxTracing.sendInTraceOf(message(null), () -> {
            throw new IllegalStateException("RabbitMQ is down");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(span("outbox transfer.completed").getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
    }

    @Test
    void shouldStillSendWhenTracingIsOff() {
        // given
        OutboxTracing off = new OutboxTracing(OpenTelemetry.noop());
        AtomicReference<Boolean> sent = new AtomicReference<>(false);

        // when
        off.sendInTraceOf(message(null), () -> sent.set(true));

        // then
        assertThat(off.currentTraceParent()).isNull();
        assertThat(sent.get()).isTrue();
    }

    private SpanData span(String name) {
        return exporter.getFinishedSpanItems().stream()
                .filter(span -> span.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No span " + name));
    }

    private static OutboxMessage message(String traceParent) {
        return new OutboxMessage(UUID.randomUUID(), "transfer.completed", "{}", traceParent);
    }
}
