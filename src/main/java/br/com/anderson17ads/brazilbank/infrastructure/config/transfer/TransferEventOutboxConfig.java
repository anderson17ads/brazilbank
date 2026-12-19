package br.com.anderson17ads.brazilbank.infrastructure.config.transfer;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox.JpaOutboxEventRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox.JpaTransferEventOutboxAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransferEventOutboxConfig {
    @Bean
    public TransferEventOutbox transferEventOutbox(
            JpaOutboxEventRepository jpaOutboxEventRepository,
            ObjectMapper objectMapper,
            OutboxTracing outboxTracing
    ) {
        return new JpaTransferEventOutboxAdapter(jpaOutboxEventRepository, objectMapper, outboxTracing);
    }
}
