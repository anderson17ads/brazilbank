package br.com.anderson17ads.brazilbank.infrastructure.config.outbox;

import br.com.anderson17ads.brazilbank.adapters.outbound.messaging.RabbitMessagePublisherAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox.JpaOutboxEventRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.outbox.JpaOutboxMessageRepositoryAdapter;
import br.com.anderson17ads.brazilbank.application.port.MessagePublisher;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog.GetOutboxBacklogUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog.GetOutboxBacklogUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCaseAdapter;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class OutboxConfig {
    @Bean
    public OutboxMessageRepository outboxMessageRepository(JpaOutboxEventRepository jpaOutboxEventRepository) {
        return new JpaOutboxMessageRepositoryAdapter(jpaOutboxEventRepository);
    }

    @Bean
    public MessagePublisher messagePublisher(RabbitTemplate rabbitTemplate) {
        return new RabbitMessagePublisherAdapter(rabbitTemplate);
    }

    @Bean
    public PublishOutboxMessagesUseCase publishOutboxMessagesUseCase(
            OutboxMessageRepository outboxMessageRepository,
            MessagePublisher messagePublisher,
            UnitOfWork unitOfWork
    ) {
        return new PublishOutboxMessagesUseCaseAdapter(outboxMessageRepository, messagePublisher, unitOfWork);
    }

    @Bean
    public GetOutboxBacklogUseCase getOutboxBacklogUseCase(OutboxMessageRepository outboxMessageRepository) {
        return new GetOutboxBacklogUseCaseAdapter(outboxMessageRepository);
    }
}
