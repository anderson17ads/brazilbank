package br.com.anderson17ads.brazilbank.adapters.inbound.management;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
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
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobsEndpointTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Mock
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Mock
    private CleanupJobLauncher cleanupJobLauncher;

    private JobsEndpoint endpoint;

    @BeforeEach
    void setUp() {
        endpoint = new JobsEndpoint(savingsYieldJobLauncher, cleanupJobLauncher);
    }

    @Test
    void shouldPayTheYieldOfTheRequestedDay() {
        // given
        LocalDate tenDaysAgo = TODAY.minusDays(10);
        when(savingsYieldJobLauncher.launch(tenDaysAgo)).thenReturn(BatchStatus.COMPLETED);

        // when
        WebEndpointResponse<Object> response = endpoint.run(SavingsYieldJobLauncher.NAME, tenDaysAgo.toString());

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        JobRunResponse body = (JobRunResponse) response.getBody();
        assertThat(body.getJob()).isEqualTo(SavingsYieldJobLauncher.NAME);
        assertThat(body.getDate()).isEqualTo(tenDaysAgo.toString());
        assertThat(body.getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void shouldPayYesterdayWhenNoDateIsGiven() {
        // given
        when(savingsYieldJobLauncher.launch(TODAY.minusDays(1))).thenReturn(BatchStatus.COMPLETED);

        // when
        WebEndpointResponse<Object> response = endpoint.run(SavingsYieldJobLauncher.NAME, null);

        // then
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void shouldRefuseTheYieldOfADayThatHasNotEnded() {
        // when
        WebEndpointResponse<Object> today = endpoint.run(SavingsYieldJobLauncher.NAME, TODAY.toString());
        WebEndpointResponse<Object> tomorrow = endpoint.run(SavingsYieldJobLauncher.NAME, TODAY.plusDays(1).toString());

        // then
        assertThat(today.getStatus()).isEqualTo(400);
        assertThat(tomorrow.getStatus()).isEqualTo(400);
        verify(savingsYieldJobLauncher, never()).launch(any());
    }

    @Test
    void shouldCleanUpTodayWhenNoDateIsGiven() {
        // given
        when(cleanupJobLauncher.launch(TODAY)).thenReturn(BatchStatus.COMPLETED);

        // when
        WebEndpointResponse<Object> response = endpoint.run(CleanupJobLauncher.NAME, null);

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(((JobRunResponse) response.getBody()).getDate()).isEqualTo(TODAY.toString());
    }

    @Test
    void shouldRefuseACleanupForAFutureDay() {
        // when
        WebEndpointResponse<Object> response = endpoint.run(CleanupJobLauncher.NAME, TODAY.plusDays(1).toString());

        // then
        assertThat(response.getStatus()).isEqualTo(400);
        verify(cleanupJobLauncher, never()).launch(any());
    }

    @Test
    void shouldRefuseADateInAnotherFormat() {
        // when
        WebEndpointResponse<Object> response = endpoint.run(SavingsYieldJobLauncher.NAME, "10/12/2026");

        // then
        assertThat(response.getStatus()).isEqualTo(400);
        verify(savingsYieldJobLauncher, never()).launch(any());
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownJob() {
        // when
        WebEndpointResponse<Object> response = endpoint.run("dropEverythingJob", null);

        // then
        assertThat(response.getStatus()).isEqualTo(404);
    }

    @ParameterizedTest
    @CsvSource({"FAILED, 500", "STARTED, 409", "UNKNOWN, 503"})
    void shouldAnswerAnErrorWhenTheJobDoesNotComplete(BatchStatus status, int httpStatus) {
        // given
        when(cleanupJobLauncher.launch(TODAY)).thenReturn(status);

        // when
        WebEndpointResponse<Object> response = endpoint.run(CleanupJobLauncher.NAME, null);

        // then the body still says what happened
        assertThat(response.getStatus()).isEqualTo(httpStatus);
        assertThat(((JobRunResponse) response.getBody()).getStatus()).isEqualTo(status.name());
    }
}
