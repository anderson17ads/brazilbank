package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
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
    private JobRepository jobRepository;

    private InterruptedJobRecovery recovery;

    @BeforeEach
    void setUp() {
        recovery = new InterruptedJobRecovery(jobRepository, STALE_AFTER);
        when(jobRepository.getJobNames()).thenReturn(Collections.singletonList(JOB));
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
        StepExecution interrupted = new StepExecution(2L, "purgeLoginAttemptsStep", execution);
        execution.addStepExecution(interrupted);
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

    private JobExecution givenRunningExecution(LocalDateTime jobLastUpdated, LocalDateTime stepLastUpdated) {
        JobExecution execution = new JobExecution(1L, new JobInstance(1L, JOB), new JobParameters());
        execution.setStatus(BatchStatus.STARTED);
        execution.setCreateTime(jobLastUpdated);
        execution.setLastUpdated(jobLastUpdated);
        StepExecution step = new StepExecution(1L, "payYieldStep", execution);
        execution.addStepExecution(step);
        step.setStatus(BatchStatus.STARTED);
        step.setLastUpdated(stepLastUpdated);
        when(jobRepository.findRunningJobExecutions(JOB)).thenReturn(new HashSet<>(Arrays.asList(execution)));
        return execution;
    }

    private static LocalDateTime minutesAgo(int minutes) {
        return LocalDateTime.now().minusMinutes(minutes);
    }
}
