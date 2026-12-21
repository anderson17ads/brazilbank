package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.listeners.TransferNotificationListener;
import br.com.anderson17ads.brazilbank.adapters.outbound.messages.EventTypes;
import br.com.anderson17ads.brazilbank.adapters.outbound.messaging.RabbitMessagePublisherAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import br.com.anderson17ads.brazilbank.infrastructure.config.messaging.RabbitConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * How many times a failing message is tried before it is set aside (spring.rabbitmq.listener.simple.retry). In its own
 * class because the spy on the use case needs an application context of its own.
 */
class NotificationRetryIntegrationTest extends IntegrationTest {
    private static final int ATTEMPTS = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @MockitoSpyBean
    private NotifyTransferUseCase notifyTransferUseCase;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @BeforeEach
    void setUp() {
        amqpAdmin.purgeQueue(TransferNotificationListener.QUEUE);
        amqpAdmin.purgeQueue(RabbitConfig.TRANSFER_NOTIFICATION_DLQ);
    }

    @Test
    void shouldTryAFailingMessageThreeTimesBeforeSettingItAside() {
        // given a transfer that does not exist: the use case fails every time
        UUID unknownTransfer = UUID.randomUUID();
        String body = String.format(
                "{\"transfer_id\":\"%s\",\"source_account_id\":\"%s\",\"target_account_id\":\"%s\",\"amount\":1.00}",
                unknownTransfer, UUID.randomUUID(), UUID.randomUUID()
        );

        // when
        rabbitTemplate.send(
                RabbitMessagePublisherAdapter.EXCHANGE,
                EventTypes.TRANSFER_COMPLETED,
                MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8)).setContentType("application/json").build()
        );

        // then it reaches the dead letter queue after exactly 3 attempts: the first one and 2 retries
        assertThat(rabbitTemplate.receive(RabbitConfig.TRANSFER_NOTIFICATION_DLQ, TIMEOUT.toMillis()))
                .as("message in the dead letter queue").isNotNull();
        verify(notifyTransferUseCase, times(ATTEMPTS))
                .execute(argThat(command -> unknownTransfer.equals(command.getTransferId())));
    }
}
