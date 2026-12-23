package br.com.anderson17ads.brazilbank.adapters.inbound.management;

import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.JobInstance;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStart;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.job.JobRunResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.boot.actuate.endpoint.SecurityContext;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobsEndpointTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final long EXECUTION_ID = 42L;
    private static final SecurityContext OPERATOR = new SecurityContext() {
        @Override
        public Principal getPrincipal() {
            return () -> "maria";
        }

        @Override
        public boolean isUserInRole(String role) {
            return "OPERATOR".equals(role);
        }
    };

    @Mock
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Mock
    private CleanupJobLauncher cleanupJobLauncher;

    @Mock
    private JobHistory history;

    private JobsEndpoint endpoint;

    @BeforeEach
    void setUp() {
        endpoint = new JobsEndpoint(savingsYieldJobLauncher, cleanupJobLauncher, history);
    }

    @Test
    void shouldAcceptTheYieldOfTheRequestedDayWithoutWaitingForTheEnd() {
        // given
        LocalDate tenDaysAgo = TODAY.minusDays(10);
        when(savingsYieldJobLauncher.launchInBackground(tenDaysAgo)).thenReturn(created(BatchStatus.STARTING));

        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, SavingsYieldJobLauncher.NAME, tenDaysAgo.toString());

        // then
        assertThat(response.getStatus()).isEqualTo(202);
        JobRunResponse body = (JobRunResponse) response.getBody();
        assertThat(body.job()).isEqualTo(SavingsYieldJobLauncher.NAME);
        assertThat(body.date()).isEqualTo(tenDaysAgo.toString());
        assertThat(body.executionId()).isEqualTo(EXECUTION_ID);
        assertThat(body.status()).isEqualTo("STARTING");
        verify(savingsYieldJobLauncher, never()).launch(any());
    }

    @Test
    void shouldPayYesterdayWhenNoDateIsGiven() {
        // given
        when(savingsYieldJobLauncher.launchInBackground(TODAY.minusDays(1))).thenReturn(created(BatchStatus.STARTING));

        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, SavingsYieldJobLauncher.NAME, null);

        // then
        assertThat(response.getStatus()).isEqualTo(202);
    }

    @Test
    void shouldAnswerAcceptedEvenWhenAQuickRunAlreadyEnded() {
        // given the background thread finished before the answer was written
        when(cleanupJobLauncher.launchInBackground(TODAY)).thenReturn(created(BatchStatus.COMPLETED));

        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, CleanupJobLauncher.NAME, null);

        // then the run was created by this call: still 202, with its id
        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(((JobRunResponse) response.getBody()).executionId()).isEqualTo(EXECUTION_ID);
    }

    @Test
    void shouldRefuseTheYieldOfADayThatHasNotEnded() {
        // when
        WebEndpointResponse<Object> today = endpoint.run(OPERATOR, SavingsYieldJobLauncher.NAME, TODAY.toString());
        WebEndpointResponse<Object> tomorrow = endpoint.run(OPERATOR, SavingsYieldJobLauncher.NAME, TODAY.plusDays(1).toString());

        // then
        assertThat(today.getStatus()).isEqualTo(400);
        assertThat(tomorrow.getStatus()).isEqualTo(400);
        verify(savingsYieldJobLauncher, never()).launchInBackground(any());
    }

    @Test
    void shouldCleanUpTodayWhenNoDateIsGiven() {
        // given
        when(cleanupJobLauncher.launchInBackground(TODAY)).thenReturn(created(BatchStatus.STARTING));

        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, CleanupJobLauncher.NAME, null);

        // then
        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(((JobRunResponse) response.getBody()).date()).isEqualTo(TODAY.toString());
    }

    @Test
    void shouldRefuseACleanupForAFutureDay() {
        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, CleanupJobLauncher.NAME, TODAY.plusDays(1).toString());

        // then
        assertThat(response.getStatus()).isEqualTo(400);
        verify(cleanupJobLauncher, never()).launchInBackground(any());
    }

    @Test
    void shouldRefuseADateInAnotherFormat() {
        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, SavingsYieldJobLauncher.NAME, "10/12/2026");

        // then
        assertThat(response.getStatus()).isEqualTo(400);
        verify(savingsYieldJobLauncher, never()).launchInBackground(any());
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownJob() {
        // when
        WebEndpointResponse<Object> run = endpoint.run(OPERATOR, "dropEverythingJob", null);
        WebEndpointResponse<Object> find = endpoint.findRun("dropEverythingJob", EXECUTION_ID);

        // then
        assertThat(run.getStatus()).isEqualTo(404);
        assertThat(find.getStatus()).isEqualTo(404);
        verify(history, never()).findRun(anyString(), anyLong());
    }

    @ParameterizedTest
    @CsvSource({"COMPLETED, 200", "STARTED, 409", "UNKNOWN, 503"})
    void shouldSayWhyNoRunWasCreated(BatchStatus reason, int httpStatus) {
        // given
        when(cleanupJobLauncher.launchInBackground(TODAY)).thenReturn(JobStart.notCreated(reason));

        // when
        WebEndpointResponse<Object> response = endpoint.run(OPERATOR, CleanupJobLauncher.NAME, null);

        // then the body still says what happened, without an id
        assertThat(response.getStatus()).isEqualTo(httpStatus);
        JobRunResponse body = (JobRunResponse) response.getBody();
        assertThat(body.status()).isEqualTo(reason.name());
        assertThat(body.executionId()).isNull();
    }

    @Test
    void shouldShowHowARunIsNow() {
        // given a yield run that already ended
        JobExecution execution = new JobExecution(EXECUTION_ID, new JobInstance(1L, "savingsYieldJob"),
                new JobParametersBuilder().addString(SavingsYieldJobLauncher.YIELD_DATE, "2026-12-10").toJobParameters());
        execution.setStatus(BatchStatus.COMPLETED);
        execution.setStartTime(LocalDateTime.now());
        execution.setEndTime(LocalDateTime.now());
        when(history.findRun(SavingsYieldJobLauncher.NAME, EXECUTION_ID)).thenReturn(Optional.of(execution));

        // when
        WebEndpointResponse<Object> response = endpoint.findRun(SavingsYieldJobLauncher.NAME, EXECUTION_ID);

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        JobRunResponse body = (JobRunResponse) response.getBody();
        assertThat(body.date()).isEqualTo("2026-12-10");
        assertThat(body.executionId()).isEqualTo(EXECUTION_ID);
        assertThat(body.status()).isEqualTo("COMPLETED");
        assertThat(body.startedAt()).isNotNull();
        assertThat(body.endedAt()).isNotNull();
    }

    @Test
    void shouldAnswerNotFoundForARunThatIsNotOfTheJob() {
        // given
        when(history.findRun(CleanupJobLauncher.NAME, EXECUTION_ID)).thenReturn(Optional.empty());

        // when
        WebEndpointResponse<Object> response = endpoint.findRun(CleanupJobLauncher.NAME, EXECUTION_ID);

        // then
        assertThat(response.getStatus()).isEqualTo(404);
    }

    private static JobStart created(BatchStatus status) {
        JobExecution execution = new JobExecution(EXECUTION_ID, new JobInstance(1L, "job"), new JobParameters());
        execution.setStatus(status);
        return JobStart.created(execution);
    }
}
