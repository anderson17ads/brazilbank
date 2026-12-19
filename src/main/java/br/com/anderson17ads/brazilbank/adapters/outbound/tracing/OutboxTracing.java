package br.com.anderson17ads.brazilbank.adapters.outbound.tracing;

import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapPropagator;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Carries a trace across the outbox. The OpenTelemetry agent follows an operation through HTTP, the database and
 * RabbitMQ on its own, but cannot know that an event recorded in a table is sent seconds later, by another thread:
 * without this, a transfer and its notification would be two unrelated traces.
 *
 * <p>Without the agent, OpenTelemetry is a no-op: nothing is recorded and messages are sent as usual.
 */
public class OutboxTracing {
    static final String TRACE_PARENT = "traceparent";
    private static final String INSTRUMENTATION_NAME = "br.com.anderson17ads.brazilbank.outbox";

    private static final TextMapGetter<Map<String, String>> MAP_GETTER =
            (carrier, key) -> carrier == null ? null : carrier.get(key);

    private final TextMapPropagator propagator;
    private final Tracer tracer;

    public OutboxTracing(OpenTelemetry openTelemetry) {
        this.propagator = openTelemetry.getPropagators().getTextMapPropagator();
        this.tracer = openTelemetry.getTracer(INSTRUMENTATION_NAME);
    }

    /**
     * @return the W3C "traceparent" of the operation running now, or null when nothing is being traced
     */
    public String currentTraceParent() {
        Map<String, String> carrier = new HashMap<>();
        propagator.inject(Context.current(), carrier, Map::put);
        return carrier.get(TRACE_PARENT);
    }

    /**
     * Sends the message inside the trace of the operation that recorded it, in a span of its own: in the timeline,
     * the gap before this span is the time the event waited in the outbox. An event without a trace stays in the
     * trace of whoever is sending it.
     */
    public void sendInTraceOf(OutboxMessage message, Runnable send) {
        Span span = tracer.spanBuilder("outbox " + message.getType())
                .setParent(contextThatRecorded(message))
                .setSpanKind(SpanKind.INTERNAL)
                .setAttribute("messaging.message.id", message.getId().toString())
                .startSpan();
        try (Scope ignored = span.makeCurrent()) {
            send.run();
        } catch (RuntimeException e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR);
            throw e;
        } finally {
            span.end();
        }
    }

    private Context contextThatRecorded(OutboxMessage message) {
        if (message.getTraceParent() == null) {
            return Context.current();
        }
        return propagator.extract(
                Context.current(), Collections.singletonMap(TRACE_PARENT, message.getTraceParent()), MAP_GETTER
        );
    }
}
