package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.job.JobInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobStarterTest {

    private static final JobParameters PARAMETERS = new JobParameters();

    @Mock
    private JobOperator jobOperator;

    @Mock
    private JobOperator backgroundJobOperator;

    @Mock
    private Job job;

    @Test
    void shouldAnswerTheStatusTheRunEndedWith() throws Exception {
        JobExecution execution = new JobExecution(1L, new JobInstance(1L, "job"), new JobParameters());
        execution.setStatus(BatchStatus.FAILED);
        when(jobOperator.start(job, PARAMETERS)).thenReturn(execution);

        assertThat(start()).isEqualTo(BatchStatus.FAILED);
    }

    @Test
    void shouldAnswerCompletedWhenTheSameParametersAlreadyFinished() throws Exception {
        when(jobOperator.start(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobInstanceAlreadyCompleteException("done"));

        assertThat(start()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void shouldAnswerStartedWhenAnotherRunIsRunningTheSameParameters() throws Exception {
        when(jobOperator.start(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobExecutionAlreadyRunningException("running"));

        assertThat(start()).isEqualTo(BatchStatus.STARTED);
    }

    @Test
    void shouldAnswerUnknownWhenTheRunCouldNotBeCreated() throws Exception {
        when(jobOperator.start(any(Job.class), any(JobParameters.class)))
                .thenThrow(new DuplicateKeyException("another instance created it first"));

        assertThat(start()).isEqualTo(BatchStatus.UNKNOWN);
    }

    @Test
    void shouldAnswerTheIdOfTheRunCreatedInTheBackground() throws Exception {
        // given the background launcher returns as soon as the run exists
        JobExecution created = new JobExecution(42L, new JobInstance(1L, "job"), new JobParameters());
        created.setStatus(BatchStatus.STARTING);
        when(backgroundJobOperator.start(job, PARAMETERS)).thenReturn(created);

        // when
        JobStart start = starter().startInBackground(job, PARAMETERS);

        // then
        assertThat(start.getExecutionId()).contains(42L);
        assertThat(start.getStatus()).isEqualTo(BatchStatus.STARTING);
        verify(jobOperator, never()).start(any(Job.class), any(JobParameters.class));
    }

    @Test
    void shouldCreateNoRunInTheBackgroundWhenTheSameParametersAlreadyFinished() throws Exception {
        // given
        when(backgroundJobOperator.start(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobInstanceAlreadyCompleteException("done"));

        // when
        JobStart start = starter().startInBackground(job, PARAMETERS);

        // then
        assertThat(start.getExecutionId()).isEmpty();
        assertThat(start.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void shouldCreateNoRunInTheBackgroundWhenAnotherRunIsRunningTheSameParameters() throws Exception {
        // given
        when(backgroundJobOperator.start(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobExecutionAlreadyRunningException("running"));

        // when
        JobStart start = starter().startInBackground(job, PARAMETERS);

        // then
        assertThat(start.getExecutionId()).isEmpty();
        assertThat(start.getStatus()).isEqualTo(BatchStatus.STARTED);
    }

    private BatchStatus start() {
        return starter().start(job, PARAMETERS);
    }

    private JobStarter starter() {
        return new JobStarter(jobOperator, backgroundJobOperator);
    }
}
