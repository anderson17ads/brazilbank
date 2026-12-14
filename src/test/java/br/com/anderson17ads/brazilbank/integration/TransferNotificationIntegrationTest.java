package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.listeners.TransferNotificationListener;
import br.com.anderson17ads.brazilbank.adapters.outbound.messages.EventTypes;
import br.com.anderson17ads.brazilbank.adapters.outbound.messaging.RabbitMessagePublisherAdapter;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.infrastructure.config.messaging.RabbitConfig;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The way of an event: outbox, RabbitMQ, consumer, notification.
 */
class TransferNotificationIntegrationTest extends IntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private CreateTransferUseCase createTransferUseCase;

    @Autowired
    private PublishOutboxMessagesUseCase publishOutboxMessagesUseCase;

    @Autowired
    private NotifyTransferUseCase notifyTransferUseCase;

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    private UUID sender;
    private UUID source;
    private UUID target;

    @BeforeEach
    void setUp() {
        amqpAdmin.purgeQueue(TransferNotificationListener.QUEUE);
        amqpAdmin.purgeQueue(RabbitConfig.TRANSFER_NOTIFICATION_DLQ);
        sender = givenCustomer();
        source = givenAccount(sender, "100.00");
        target = givenAccount(sender, "0.00");
    }

    @Test
    void shouldNotifyBothSidesWhenTransferIsMade() {
        // given
        Transfer transfer = transfer("25.00");
        assertThat(count("notifications")).isZero();

        // when
        int published = publishOutboxMessagesUseCase.execute();

        // then
        assertThat(published).isEqualTo(1);
        assertThat(publishOutboxMessagesUseCase.execute()).isZero();
        awaitNotifications(transfer, 2);
        assertThat(messages("TRANSFER_SENT")).containsExactly("You sent R$ 25.00 to account " + numberOf(target));
        assertThat(messages("TRANSFER_RECEIVED")).containsExactly("You received R$ 25.00 from account " + numberOf(source));
    }

    @Test
    void shouldShowEachCustomerOnlyTheirOwnNotifications() {
        // given
        UUID receiver = createCustomerUseCase.execute(new CreateCustomerCommand(
                "João Pereira", "joao.pereira@example.com", "12345678909", "11900000000", LocalDate.of(1985, 3, 10),
                PASSWORD
        )).getId();
        target = givenAccount(receiver, "0.00");

        // when: one at a time, because notifications of the same millisecond have no defined order
        transferAndAwaitNotifications("10.00");
        transferAndAwaitNotifications("20.00");

        // then: newest first
        assertThat(notificationsSeenBy(receiver)).containsExactly(
                "You received R$ 20.00 from account " + numberOf(source),
                "You received R$ 10.00 from account " + numberOf(source)
        );
        assertThat(notificationsSeenBy(sender)).containsExactly(
                "You sent R$ 20.00 to account " + numberOf(target),
                "You sent R$ 10.00 to account " + numberOf(target)
        );
    }

    @Test
    void shouldNotifyOnlyOnceWhenTheMessageIsDeliveredAgain() {
        // given
        Transfer repeated = transfer("10.00");
        publishOutboxMessagesUseCase.execute();
        awaitNotifications(repeated, 2);

        // when: as if the application had stopped before marking the event as published
        jdbcTemplate.update("UPDATE outbox_events SET published_at = NULL");
        Transfer next = transfer("5.00");
        assertThat(publishOutboxMessagesUseCase.execute()).isEqualTo(2);

        // then: messages are consumed in order, so when the next one arrives the repeated one was handled
        awaitNotifications(next, 2);
        assertThat(notificationsOf(repeated)).isEqualTo(2);
        assertThat(rabbitTemplate.receive(RabbitConfig.TRANSFER_NOTIFICATION_DLQ)).isNull();
    }

    @Test
    void shouldNotifyOnlyOnceWhenDeliveriesAreSimultaneous() throws Exception {
        // given
        Transfer transfer = transfer("10.00");
        NotifyTransferCommand command = new NotifyTransferCommand(
                transfer.getId(), source, target, transfer.getAmount().getAmount()
        );

        // when
        Simultaneously.run(8, i -> () -> {
            notifyTransferUseCase.execute(command);
            return i;
        });

        // then
        assertThat(notificationsOf(transfer)).isEqualTo(2);
    }

    @Test
    void shouldSendEachEventOnceWhenInstancesPublishSimultaneously() throws Exception {
        // given
        for (int i = 0; i < 10; i++) {
            transfer("1.00");
        }

        // when
        List<Object> published = Simultaneously.run(5, i -> () -> publishOutboxMessagesUseCase.execute());

        // then
        assertThat(published).hasOnlyElementsOfType(Integer.class);
        assertThat(published.stream().mapToInt(Integer.class::cast).sum()).isEqualTo(10);
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count("notifications")).isEqualTo(20));
    }

    @Test
    void shouldSetAsideMessagesThatCannotBeProcessed() {
        // given
        String unknownTransfer = String.format(
                "{\"transfer_id\":\"%s\",\"source_account_id\":\"%s\",\"target_account_id\":\"%s\",\"amount\":1.00}",
                UUID.randomUUID(), UUID.randomUUID(), target
        );
        Transfer valid = transfer("25.00");

        // when
        send("this is not json");
        send(unknownTransfer);
        publishOutboxMessagesUseCase.execute();

        // then: the bad ones go to the dead letter queue and do not block the valid one
        awaitNotifications(valid, 2);
        assertThat(nextDeadLetter()).isEqualTo("this is not json");
        assertThat(nextDeadLetter()).isEqualTo(unknownTransfer);
    }

    private Transfer transfer(String amount) {
        return createTransferUseCase.execute(
                new CreateTransferCommand(source, target, new BigDecimal(amount), UUID.randomUUID())
        );
    }

    private void send(String body) {
        rabbitTemplate.send(
                RabbitMessagePublisherAdapter.EXCHANGE,
                EventTypes.TRANSFER_COMPLETED,
                MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8)).setContentType("application/json").build()
        );
    }

    private String nextDeadLetter() {
        Message message = rabbitTemplate.receive(RabbitConfig.TRANSFER_NOTIFICATION_DLQ, TIMEOUT.toMillis());
        assertThat(message).as("message in the dead letter queue").isNotNull();
        return new String(message.getBody(), StandardCharsets.UTF_8);
    }

    private void transferAndAwaitNotifications(String amount) {
        Transfer transfer = transfer(amount);
        publishOutboxMessagesUseCase.execute();
        awaitNotifications(transfer, 2);
    }

    private void awaitNotifications(Transfer transfer, int expected) {
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(notificationsOf(transfer)).isEqualTo(expected));
    }

    private int notificationsOf(Transfer transfer) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notifications WHERE transfer_id = ?", Integer.class, transfer.getId()
        );
    }

    private List<String> notificationsSeenBy(UUID customerId) {
        JsonNode page = restTemplate.getForObject("/customers/{id}/notifications", JsonNode.class, customerId);
        return page.get("content").findValuesAsText("message");
    }

    private List<String> messages(String type) {
        return jdbcTemplate.queryForList("SELECT message FROM notifications WHERE type = ?", String.class, type);
    }

    private String numberOf(UUID accountId) {
        return jdbcTemplate.queryForObject("SELECT number FROM accounts WHERE id = ?", String.class, accountId);
    }
}
