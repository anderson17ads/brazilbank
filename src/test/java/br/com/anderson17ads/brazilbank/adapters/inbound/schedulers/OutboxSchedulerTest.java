package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.application.usecase.outbox.publish.PublishOutboxMessagesUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
}
