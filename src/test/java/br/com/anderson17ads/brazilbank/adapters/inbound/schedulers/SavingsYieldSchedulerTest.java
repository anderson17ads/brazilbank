package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SavingsYieldSchedulerTest {

    @Mock
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @InjectMocks
    private SavingsYieldScheduler scheduler;

    @Test
    void shouldPayEveryPendingDayUpToYesterday() {
        scheduler.payPendingYields();

        verify(savingsYieldJobLauncher).launchPending(LocalDate.now());
    }

    @Test
    void shouldKeepTheSchedulerAliveWhenPayingFails() {
        doThrow(new IllegalStateException("database down")).when(savingsYieldJobLauncher).launchPending(any(LocalDate.class));

        assertThatCode(scheduler::payPendingYields).doesNotThrowAnyException();
    }
}
