package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.job.JobInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CleanupJobLauncherTest {

    @Mock
    private JobStarter jobStarter;

    @Mock
    private Job job;

    @Test
    void shouldRunTheJobOnceForTheDay() {
        // given
        when(jobStarter.start(eq(job), any(JobParameters.class))).thenReturn(BatchStatus.COMPLETED);

        // when
        BatchStatus status = new CleanupJobLauncher(jobStarter, job).launch(LocalDate.of(2026, 12, 18));

        // then
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobStarter).start(eq(job), parameters.capture());
        assertThat(parameters.getValue().getString(CleanupJobLauncher.RUN_DATE)).isEqualTo("2026-12-18");
    }

    @Test
    void shouldRunTheDayInTheBackground() {
        // given
        JobStart created = JobStart.created(new JobExecution(7L, new JobInstance(1L, "job"), new JobParameters()));
        when(jobStarter.startInBackground(eq(job), any(JobParameters.class))).thenReturn(created);

        // when
        JobStart start = new CleanupJobLauncher(jobStarter, job).launchInBackground(LocalDate.of(2026, 12, 18));

        // then
        assertThat(start).isSameAs(created);
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobStarter).startInBackground(eq(job), parameters.capture());
        assertThat(parameters.getValue().getString(CleanupJobLauncher.RUN_DATE)).isEqualTo("2026-12-18");
    }
}
