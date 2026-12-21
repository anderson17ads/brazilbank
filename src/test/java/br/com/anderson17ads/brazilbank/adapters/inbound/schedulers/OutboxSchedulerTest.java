package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxSchedulerTest {

    @Mock
    private PublishOutboxMessagesUseCase publishOutboxMessagesUseCase;

    @InjectMocks
    private OutboxScheduler scheduler;

    @Test
    void shouldPublishUntilNothingIsPending() {
        when(publishOutboxMessagesUseCase.execute()).thenReturn(100, 30, 0);

        scheduler.publishPending();

        verify(publishOutboxMessagesUseCase, times(3)).execute();
    }

    @Test
    void shouldWaitForNextRunWhenPublishingFails() {
        when(publishOutboxMessagesUseCase.execute()).thenThrow(new IllegalStateException("Connection refused"));

        assertThatCode(() -> scheduler.publishPending()).doesNotThrowAnyException();
        verify(publishOutboxMessagesUseCase).execute();
    }

    @Test
    void shouldMarkTheTraceOfTheRunAsAnErrorWhenPublishingFails() {
        // given: the span the OpenTelemetry agent opens around each run
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        Span run = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build()
                .get("test")
                .spanBuilder("OutboxScheduler.publishPending")
                .startSpan();
        when(publishOutboxMessagesUseCase.execute()).thenThrow(new IllegalStateException("Connection refused"));

        // when
        try (Scope ignored = run.makeCurrent()) {
            scheduler.publishPending();
        } finally {
            run.end();
        }

        // then: the failure was caught, but the trace still shows it (and the collector keeps traces with errors)
        SpanData finished = exporter.getFinishedSpanItems().getFirst();
        assertThat(finished.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(finished.getEvents()).extracting("name").containsExactly("exception");
    }
}
