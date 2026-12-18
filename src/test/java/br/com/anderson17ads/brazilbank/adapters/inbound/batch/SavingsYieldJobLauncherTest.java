package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.dao.DuplicateKeyException;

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
    private JobLauncher jobLauncher;

    @Mock
    private Job job;

    @Mock
    private SavingsYieldJobHistory history;

    private SavingsYieldJobLauncher launcher;

    @BeforeEach
    void setUp() {
        launcher = new SavingsYieldJobLauncher(jobLauncher, job, history);
    }

    @Test
    void shouldLaunchOnlyYesterdayWhenTheJobNeverRan() throws Exception {
        // given
        when(history.lastCompletedYieldDate()).thenReturn(Optional.empty());
        givenEveryRunEndsWith(BatchStatus.COMPLETED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-17");
    }

    @Test
    void shouldLaunchNothingWhenYesterdayIsAlreadyPaid() throws Exception {
        // given
        when(history.lastCompletedYieldDate()).thenReturn(Optional.of(LocalDate.of(2026, 12, 17)));

        // when
        launcher.launchPending(TODAY);

        // then
        verify(jobLauncher, never()).run(any(Job.class), any(JobParameters.class));
    }

    @Test
    void shouldLaunchEveryMissedDayOldestFirst() throws Exception {
        // given
        when(history.lastCompletedYieldDate()).thenReturn(Optional.of(LocalDate.of(2026, 12, 14)));
        givenEveryRunEndsWith(BatchStatus.COMPLETED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-15", "2026-12-16", "2026-12-17");
    }

    @Test
    void shouldGoBackAtMostSevenDaysWhenTheLastPaidDayIsOlder() throws Exception {
        // given
        when(history.lastCompletedYieldDate()).thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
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
        when(history.lastCompletedYieldDate()).thenReturn(Optional.of(LocalDate.of(2026, 12, 14)));
        givenEveryRunEndsWith(BatchStatus.FAILED);

        // when
        launcher.launchPending(TODAY);

        // then
        assertThat(launchedDates()).containsExactly("2026-12-15");
    }

    @Test
    void shouldAnswerCompletedWhenTheDayWasAlreadyPaid() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobInstanceAlreadyCompleteException("done"));

        assertThat(launcher.launch(LocalDate.of(2026, 12, 17))).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void shouldAnswerStartedWhenAnotherRunIsPayingTheDay() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobExecutionAlreadyRunningException("running"));

        assertThat(launcher.launch(LocalDate.of(2026, 12, 17))).isEqualTo(BatchStatus.STARTED);
    }

    @Test
    void shouldAnswerUnknownWhenTheRunCouldNotBeCreated() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new DuplicateKeyException("another instance created it first"));

        assertThat(launcher.launch(LocalDate.of(2026, 12, 17))).isEqualTo(BatchStatus.UNKNOWN);
    }

    private void givenEveryRunEndsWith(BatchStatus status) throws Exception {
        JobExecution execution = new JobExecution(1L);
        execution.setStatus(status);
        when(jobLauncher.run(eq(job), any(JobParameters.class))).thenReturn(execution);
    }

    private List<String> launchedDates() throws Exception {
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobLauncher, atLeastOnce()).run(eq(job), parameters.capture());
        return parameters.getAllValues().stream()
                .map(p -> p.getString(SavingsYieldJobLauncher.YIELD_DATE))
                .collect(Collectors.toList());
    }
}
