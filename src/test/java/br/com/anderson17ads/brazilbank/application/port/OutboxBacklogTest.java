package br.com.anderson17ads.brazilbank.application.port;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxBacklogTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2025, 9, 30, 10, 0, 0);

    @Test
    void shouldMeasureHowLongTheOldestPendingEventHasBeenWaiting() {
        // given
        OutboxBacklog backlog = new OutboxBacklog(3, NOW.minusSeconds(90));

        // when / then
        assertThat(backlog.oldestPendingAge(NOW)).isEqualTo(Duration.ofSeconds(90));
    }

    @Test
    void shouldReportZeroAgeWhenNothingIsPending() {
        // given
        OutboxBacklog backlog = OutboxBacklog.empty();

        // when / then
        assertThat(backlog.getPendingCount()).isZero();
        assertThat(backlog.getOldestPendingCreatedAt()).isEmpty();
        assertThat(backlog.oldestPendingAge(NOW)).isEqualTo(Duration.ZERO);
    }

    @Test
    void shouldReportZeroAgeWhenEventSeemsToComeFromTheFuture() {
        // given: clocks of different machines are never exactly the same
        OutboxBacklog backlog = new OutboxBacklog(1, NOW.plusSeconds(2));

        // when / then
        assertThat(backlog.oldestPendingAge(NOW)).isEqualTo(Duration.ZERO);
    }
}
