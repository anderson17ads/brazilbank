package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;

/**
 * A scheduler catches what fails, so the next run tries again. The exception then never reaches the OpenTelemetry
 * agent, and the trace of the run would look like a success. Marking its span as an error keeps the failure visible,
 * and the collector keeps every trace with an error (monitoring/otel-collector).
 * Without the agent (e.g. in tests), there is no span and this does nothing.
 */
final class RunFailure {

    private RunFailure() {
    }

    static void markInTrace(RuntimeException exception) {
        Span run = Span.current();
        run.recordException(exception);
        run.setStatus(StatusCode.ERROR);
    }
}
