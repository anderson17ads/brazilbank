package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CleanupSchedulerTest {

    @Mock
    private CleanupJobLauncher cleanupJobLauncher;

    @InjectMocks
    private CleanupScheduler scheduler;

    @Test
    void shouldRunTheCleanupOfToday() {
        scheduler.deleteOldRows();

        verify(cleanupJobLauncher).launch(LocalDate.now());
    }

    @Test
    void shouldKeepTheSchedulerAliveWhenTheCleanupFails() {
        when(cleanupJobLauncher.launch(any(LocalDate.class))).thenThrow(new IllegalStateException("database down"));

        assertThatCode(scheduler::deleteOldRows).doesNotThrowAnyException();
    }
}
