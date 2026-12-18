package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobStarterTest {

    private static final JobParameters PARAMETERS = new JobParameters();

    @Mock
    private JobLauncher jobLauncher;

    @Mock
    private Job job;

    @Test
    void shouldAnswerTheStatusTheRunEndedWith() throws Exception {
        JobExecution execution = new JobExecution(1L);
        execution.setStatus(BatchStatus.FAILED);
        when(jobLauncher.run(job, PARAMETERS)).thenReturn(execution);

        assertThat(start()).isEqualTo(BatchStatus.FAILED);
    }

    @Test
    void shouldAnswerCompletedWhenTheSameParametersAlreadyFinished() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobInstanceAlreadyCompleteException("done"));

        assertThat(start()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void shouldAnswerStartedWhenAnotherRunIsRunningTheSameParameters() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new JobExecutionAlreadyRunningException("running"));

        assertThat(start()).isEqualTo(BatchStatus.STARTED);
    }

    @Test
    void shouldAnswerUnknownWhenTheRunCouldNotBeCreated() throws Exception {
        when(jobLauncher.run(any(Job.class), any(JobParameters.class)))
                .thenThrow(new DuplicateKeyException("another instance created it first"));

        assertThat(start()).isEqualTo(BatchStatus.UNKNOWN);
    }

    private BatchStatus start() {
        return new JobStarter(jobLauncher).start(job, PARAMETERS);
    }
}
