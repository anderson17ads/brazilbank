package br.com.anderson17ads.brazilbank.application.usecase.outbox.purge;

import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurgePublishedOutboxEventsUseCaseAdapterTest {

    @Mock
    private OutboxMessageRepository outboxMessageRepository;

    @Test
    void shouldDeleteEventsSentBeforeTheRetentionPeriod() {
        // given
        when(outboxMessageRepository.deletePublishedBefore(any(LocalDateTime.class), eq(1000))).thenReturn(1000);
        PurgePublishedOutboxEventsUseCaseAdapter useCase =
                new PurgePublishedOutboxEventsUseCaseAdapter(outboxMessageRepository, Duration.ofDays(7));

        // when
        int deleted = useCase.execute(1000);

        // then
        assertThat(deleted).isEqualTo(1000);
        ArgumentCaptor<LocalDateTime> publishedBefore = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(outboxMessageRepository).deletePublishedBefore(publishedBefore.capture(), eq(1000));
        assertThat(publishedBefore.getValue())
                .isBetween(LocalDateTime.now().minusDays(7).minusMinutes(1), LocalDateTime.now().minusDays(7));
    }
}
