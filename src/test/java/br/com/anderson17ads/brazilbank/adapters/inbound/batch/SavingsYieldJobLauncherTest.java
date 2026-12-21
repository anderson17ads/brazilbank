package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.job.JobInstance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavingsYieldJobLauncherTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    @Mock
    private JobOperator jobOperator;

    @Mock
    private JobOperator backgroundJobOperator;

    @Mock
    private Job job;

    @Mock
    private JobHistory history;

    private SavingsYieldJobLauncher launcher;

    @BeforeEach
    void setUp() {
        launcher = new SavingsYieldJobLauncher(new JobStarter(jobOperator, backgroundJobOperator), job, history);
    }

    @Test
    void shouldLaunchOnlyYesterdayWhenTheJobNeverRan() throws Exception {
        // given
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.empty());
        givenEveryRunEndsWith(BatchStatus.COMPLETED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-17");
    }

    @Test
    void shouldLaunchNothingWhenYesterdayIsAlreadyPaid() throws Exception {
        // given
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.of(2026, 12, 17)));

        // when
        launcher.launchPending(TODAY);

        // then
        verify(jobOperator, never()).start(any(Job.class), any(JobParameters.class));
    }

    @Test
    void shouldLaunchEveryMissedDayOldestFirst() throws Exception {
        // given
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.of(2026, 12, 14)));
        givenEveryRunEndsWith(BatchStatus.COMPLETED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-15", "2026-12-16", "2026-12-17");
    }

    @Test
    void shouldGoBackAtMostSevenDaysWhenTheLastPaidDayIsOlder() throws Exception {
        // given
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        givenEveryRunEndsWith(BatchStatus.COMPLETED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).hasSize(SavingsYieldJobLauncher.MAX_CATCH_UP_DAYS)
                .startsWith("2026-12-11").endsWith("2026-12-17");
    }

    @Test
    void shouldStopAtTheFirstDayThatDoesNotComplete() throws Exception {
        // given
        when(history.lastCompletedDate(SavingsYieldJobLauncher.NAME, SavingsYieldJobLauncher.YIELD_DATE)).thenReturn(Optional.of(LocalDate.of(2026, 12, 14)));
        givenEveryRunEndsWith(BatchStatus.FAILED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-15");
    }

    @Test
    void shouldPayADayInTheBackground() throws Exception {
        // given
        JobExecution created = new JobExecution(7L, new JobInstance(1L, "job"), new JobParameters());
        created.setStatus(BatchStatus.STARTING);
        when(backgroundJobOperator.start(eq(job), any(JobParameters.class))).thenReturn(created);

        // when
        JobStart start = launcher.launchInBackground(LocalDate.of(2026, 12, 10));

        // then the day goes to the background launcher, never to the one that waits
        assertThat(start.getExecutionId()).contains(7L);
        assertThat(start.getStatus()).isEqualTo(BatchStatus.STARTING);
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(backgroundJobOperator).start(eq(job), parameters.capture());
        assertThat(parameters.getValue().getString(SavingsYieldJobLauncher.YIELD_DATE)).isEqualTo("2026-12-10");
        verify(jobOperator, never()).start(any(Job.class), any(JobParameters.class));
    }

    private void givenEveryRunEndsWith(BatchStatus status) throws Exception {
        JobExecution execution = new JobExecution(1L, new JobInstance(1L, "job"), new JobParameters());
        execution.setStatus(status);
        when(jobOperator.start(eq(job), any(JobParameters.class))).thenReturn(execution);
    }

    private List<String> launchedDates() throws Exception {
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobOperator, atLeastOnce()).start(eq(job), parameters.capture());
        return parameters.getAllValues().stream()
                .map(p -> p.getString(SavingsYieldJobLauncher.YIELD_DATE))
                .collect(Collectors.toList());
    }
}
