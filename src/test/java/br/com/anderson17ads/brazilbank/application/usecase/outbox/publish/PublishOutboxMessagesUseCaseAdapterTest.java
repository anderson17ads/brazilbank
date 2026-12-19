package br.com.anderson17ads.brazilbank.application.usecase.outbox.publish;

import br.com.anderson17ads.brazilbank.application.port.MessagePublisher;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessage;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublishOutboxMessagesUseCaseAdapterTest {

    private static final List<OutboxMessage> MESSAGES = Arrays.asList(
            new OutboxMessage(UUID.randomUUID(), "transfer.completed", "{}", null),
            new OutboxMessage(UUID.randomUUID(), "transfer.completed", "{}", null)
    );

    @Mock
    private OutboxMessageRepository outboxMessageRepository;

    @Mock
    private MessagePublisher messagePublisher;

    private PublishOutboxMessagesUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                return operation.get();
            }
        };
        useCase = new PublishOutboxMessagesUseCaseAdapter(outboxMessageRepository, messagePublisher, unitOfWork);
    }

    @Test
    void shouldMarkMessagesOnlyAfterPublishingThem() {
        // given
        when(outboxMessageRepository.findPendingWithLock(PublishOutboxMessagesUseCaseAdapter.BATCH_SIZE)).thenReturn(MESSAGES);

        // when
        int published = useCase.execute();

        // then
        assertThat(published).isEqualTo(2);
        InOrder order = inOrder(messagePublisher, outboxMessageRepository);
        order.verify(messagePublisher).publish(MESSAGES);
        order.verify(outboxMessageRepository).markAsPublished(MESSAGES);
    }

    @Test
    void shouldKeepMessagesPendingWhenPublishingFails() {
        // given
        when(outboxMessageRepository.findPendingWithLock(anyInt())).thenReturn(MESSAGES);
        doThrow(new IllegalStateException("Connection refused")).when(messagePublisher).publish(MESSAGES);

        // when / then
        assertThatThrownBy(() -> useCase.execute()).isInstanceOf(IllegalStateException.class);
        verify(outboxMessageRepository, never()).markAsPublished(any());
    }

    @Test
    void shouldNotCallTheBrokerWhenNothingIsPending() {
        // given
        when(outboxMessageRepository.findPendingWithLock(anyInt())).thenReturn(Collections.emptyList());

        // when / then
        assertThat(useCase.execute()).isZero();
        verifyNoInteractions(messagePublisher);
    }
}
