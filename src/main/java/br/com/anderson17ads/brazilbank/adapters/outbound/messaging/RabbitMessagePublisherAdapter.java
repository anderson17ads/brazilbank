package br.com.anderson17ads.brazilbank.adapters.outbound.messaging;

import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.MessagePublisher;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class RabbitMessagePublisherAdapter implements MessagePublisher {
    public static final String EXCHANGE = "brazilbank.events";
    private static final long CONFIRM_TIMEOUT_MILLIS = 5_000;

    private final RabbitTemplate rabbitTemplate;
    private final OutboxTracing outboxTracing;

    public RabbitMessagePublisherAdapter(RabbitTemplate rabbitTemplate, OutboxTracing outboxTracing) {
        this.rabbitTemplate = rabbitTemplate;
        this.outboxTracing = outboxTracing;
    }

    /**
     * Sending without waiting for the confirmation would not tell whether RabbitMQ really stored the messages.
     * One wait for the whole batch is much faster than one per message.
     */
    @Override
    public void publish(List<OutboxMessage> messages) {
        rabbitTemplate.invoke(operations -> {
            messages.forEach(message -> outboxTracing.sendInTraceOf(
                    message, () -> operations.send(EXCHANGE, message.getType(), toAmqpMessage(message))
            ));
            operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MILLIS);
            return null;
        });
    }

    private static Message toAmqpMessage(OutboxMessage message) {
        return MessageBuilder
                .withBody(message.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(message.getId().toString())
                .build();
    }
}
