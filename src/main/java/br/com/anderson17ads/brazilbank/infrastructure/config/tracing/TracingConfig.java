package br.com.anderson17ads.brazilbank.infrastructure.config.tracing;

import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The traces are recorded by the OpenTelemetry agent, attached to the JVM (-javaagent), not by a library of the
 * application. GlobalOpenTelemetry returns the agent's instance when it is attached, and a no-op one otherwise.
 */
@Configuration
public class TracingConfig {
    @Bean
    public OpenTelemetry openTelemetry() {
        return GlobalOpenTelemetry.get();
    }

    @Bean
    public OutboxTracing outboxTracing(OpenTelemetry openTelemetry) {
        return new OutboxTracing(openTelemetry);
    }
}
