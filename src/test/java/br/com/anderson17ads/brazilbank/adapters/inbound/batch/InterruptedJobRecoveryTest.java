package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobInstance;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterruptedJobRecoveryTest {

    private static final String JOB = "savingsYieldJob";
    private static final Duration STALE_AFTER = Duration.ofMinutes(10);

    @Mock
    private JobExplorer jobExplorer;

    @Mock
    private JobRepository jobRepository;

    private InterruptedJobRecovery recovery;

    @BeforeEach
    void setUp() {
        recovery = new InterruptedJobRecovery(jobExplorer, jobRepository, STALE_AFTER);
        when(jobExplorer.getJobNames()).thenReturn(Collections.singletonList(JOB));
    }

    @Test
    void shouldMarkAsFailedARunThatWroteNothingForTooLong() {
        // given
        JobExecution execution = givenRunningExecution(minutesAgo(30), minutesAgo(25));

        // when
        int recovered = recovery.markInterruptedRunsAsFailed();

        // then the run and its unfinished step are failed, so Spring Batch accepts a restart
        assertThat(recovered).isEqualTo(1);
        StepExecution step = execution.getStepExecutions().iterator().next();
        assertThat(step.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(step.getEndTime()).isNotNull();
        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(execution.getEndTime()).isNotNull();
        assertThat(execution.getExitStatus().getExitDescription()).contains(InterruptedJobRecovery.REASON);
        verify(jobRepository).update(step);
        verify(jobRepository).update(execution);
    }

    @Test
    void shouldLeaveAloneARunWhoseStepWroteRecently() {
        // given the run started long ago, but its step committed a chunk a minute ago
        givenRunningExecution(minutesAgo(60), minutesAgo(1));

        // when
        int recovered = recovery.markInterruptedRunsAsFailed();

        // then
        assertThat(recovered).isZero();
        verify(jobRepository, never()).update(any(JobExecution.class));
        verify(jobRepository, never()).update(any(StepExecution.class));
    }

    @Test
    void shouldLeaveAloneARunThatWroteSomethingAfterItWasRead() {
        // given
        JobExecution execution = givenRunningExecution(minutesAgo(30), minutesAgo(25));
        doThrow(new OptimisticLockingFailureException("version changed")).when(jobRepository).update(any(StepExecution.class));

        // when
        int recovered = recovery.markInterruptedRunsAsFailed();

        // then
        assertThat(recovered).isZero();
        verify(jobRepository, never()).update(execution);
    }

    @Test
    void shouldNotTouchStepsThatAlreadyFinished() {
        // given the first step completed, the second was interrupted
        JobExecution execution = givenRunningExecution(minutesAgo(30), minutesAgo(28));
        StepExecution interrupted = execution.createStepExecution("purgeLoginAttemptsStep");
        interrupted.setLastUpdated(minutesAgo(25));
        StepExecution finished = execution.getStepExecutions().iterator().next();
        finished.setStatus(BatchStatus.COMPLETED);
        finished.setEndTime(minutesAgo(28));

        // when
        recovery.markInterruptedRunsAsFailed();

        // then
        assertThat(finished.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(interrupted.getStatus()).isEqualTo(BatchStatus.FAILED);
        verify(jobRepository, never()).update(finished);
        verify(jobRepository).update(interrupted);
    }

    private JobExecution givenRunningExecution(Date jobLastUpdated, Date stepLastUpdated) {
        JobExecution execution = new JobExecution(new JobInstance(1L, JOB), 1L, new JobParameters(), null);
        execution.setStatus(BatchStatus.STARTED);
        execution.setCreateTime(jobLastUpdated);
        execution.setLastUpdated(jobLastUpdated);
        StepExecution step = execution.createStepExecution("payYieldStep");
        step.setStatus(BatchStatus.STARTED);
        step.setLastUpdated(stepLastUpdated);
        when(jobExplorer.findRunningJobExecutions(JOB)).thenReturn(new HashSet<>(Arrays.asList(execution)));
        return execution;
    }

    private static Date minutesAgo(int minutes) {
        return new Date(System.currentTimeMillis() - Duration.ofMinutes(minutes).toMillis());
    }
}
