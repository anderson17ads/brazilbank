package br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog;

import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;
import br.com.anderson17ads.brazilbank.application.port.OutboxMessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetOutboxBacklogUseCaseAdapterTest {

    @Mock
    private OutboxMessageRepository outboxMessageRepository;

    @InjectMocks
    private GetOutboxBacklogUseCaseAdapter useCase;

    @Test
    void shouldReturnWhatIsWaitingInTheOutbox() {
        // given
        OutboxBacklog backlog = new OutboxBacklog(2, LocalDateTime.of(2025, 9, 30, 10, 0, 0));
        when(outboxMessageRepository.findBacklog()).thenReturn(backlog);

        // when
        OutboxBacklog result = useCase.execute();

        // then
        assertThat(result).isSameAs(backlog);
    }
}
