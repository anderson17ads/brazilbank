package br.com.anderson17ads.brazilbank.infrastructure.config.messaging;

import br.com.anderson17ads.brazilbank.adapters.inbound.listeners.TransferNotificationListener;
import br.com.anderson17ads.brazilbank.adapters.outbound.messages.EventTypes;
import br.com.anderson17ads.brazilbank.adapters.outbound.messaging.RabbitMessagePublisherAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exchange and queues, created in RabbitMQ when the application connects.
 * The publisher knows only the exchange: a new consumer brings its own queue, without changing who publishes.
 */
@Configuration
public class RabbitConfig {
    private static final String DEFAULT_EXCHANGE = "";
    public static final String TRANSFER_NOTIFICATION_DLQ = TransferNotificationListener.QUEUE + ".dlq";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(RabbitMessagePublisherAdapter.EXCHANGE);
    }

    @Bean
    public Queue transferNotificationQueue() {
        return QueueBuilder.durable(TransferNotificationListener.QUEUE)
                .deadLetterExchange(DEFAULT_EXCHANGE)
                .deadLetterRoutingKey(TRANSFER_NOTIFICATION_DLQ)
                .build();
    }

    /**
     * Keeps the messages that failed every attempt, so that someone can investigate them.
     */
    @Bean
    public Queue transferNotificationDeadLetterQueue() {
        return QueueBuilder.durable(TRANSFER_NOTIFICATION_DLQ).build();
    }

    @Bean
    public Binding transferNotificationBinding(Queue transferNotificationQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(transferNotificationQueue).to(eventsExchange).with(EventTypes.TRANSFER_COMPLETED);
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
