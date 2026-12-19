package br.com.anderson17ads.brazilbank.adapters.inbound.management;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.job.JobRunResponse;
import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.boot.actuate.endpoint.annotation.Selector;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.boot.actuate.endpoint.web.annotation.WebEndpoint;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

/**
 * Runs a job by hand: {@code POST /actuator/jobs/{name}}, with an optional {@code {"date": "2026-12-10"}}.
 * For what the schedulers do not do alone: a yield day more than 7 days late, or a cleanup after a missed night.
 * <p>
 * It answers only on the management port, which stays in the internal network: there is no admin user, so the
 * network is the protection, as for health and metrics. The run goes through the same launchers as the schedulers,
 * so Spring Batch still refuses a day that already finished, and a failed day continues from where it stopped.
 * The answer comes when the job ends.
 */
@Component
@WebEndpoint(id = "jobs")
public class JobsEndpoint {
    private static final Logger LOGGER = LoggerFactory.getLogger(JobsEndpoint.class);

    private final SavingsYieldJobLauncher savingsYieldJobLauncher;
    private final CleanupJobLauncher cleanupJobLauncher;

    public JobsEndpoint(SavingsYieldJobLauncher savingsYieldJobLauncher, CleanupJobLauncher cleanupJobLauncher) {
        this.savingsYieldJobLauncher = savingsYieldJobLauncher;
        this.cleanupJobLauncher = cleanupJobLauncher;
    }

    /**
     * @param date savings yield: the day to pay (default yesterday; only days that already ended).
     *             Cleanup: the day of the run (default today). Spring Batch runs each day once.
     */
    @WriteOperation
    public WebEndpointResponse<Object> run(@Selector String name, @Nullable String date) {
        LocalDate today = LocalDate.now();
        switch (name) {
            case SavingsYieldJobLauncher.NAME:
                return run(name, date, today.minusDays(1), today, savingsYieldJobLauncher::launch);
            case CleanupJobLauncher.NAME:
                return run(name, date, today, today.plusDays(1), cleanupJobLauncher::launch);
            default:
                return error(WebEndpointResponse.STATUS_NOT_FOUND, "Unknown job. Known jobs: "
                        + SavingsYieldJobLauncher.NAME + ", " + CleanupJobLauncher.NAME);
        }
    }

    /**
     * @param firstRefusedDate the first day the job cannot run for (e.g. today for the yield: the day has not ended)
     */
    private WebEndpointResponse<Object> run(
            String job,
            @Nullable String requestedDate,
            LocalDate defaultDate,
            LocalDate firstRefusedDate,
            Function<LocalDate, BatchStatus> launch
    ) {
        LocalDate date;
        try {
            date = requestedDate == null ? defaultDate : LocalDate.parse(requestedDate);
        } catch (DateTimeParseException e) {
            return error(WebEndpointResponse.STATUS_BAD_REQUEST, "date must be in the format yyyy-MM-dd");
        }
        if (!date.isBefore(firstRefusedDate)) {
            return error(WebEndpointResponse.STATUS_BAD_REQUEST,
                    "date must be before " + firstRefusedDate + " for " + job);
        }

        BatchStatus status = launch.apply(date);
        LOGGER.info("Job run by hand",
                StructuredArguments.kv("job", job), StructuredArguments.kv("date", date.toString()),
                StructuredArguments.kv("status", status.name()));
        return new WebEndpointResponse<>(new JobRunResponse(job, date.toString(), status.name()), httpStatusOf(status));
    }

    private static int httpStatusOf(BatchStatus status) {
        switch (status) {
            case COMPLETED:
                return WebEndpointResponse.STATUS_OK;
            case STARTED:
                // Another instance is running the same day: wait for it
                return HttpStatus.CONFLICT.value();
            case UNKNOWN:
                // The run could not be created: trying again is safe
                return WebEndpointResponse.STATUS_SERVICE_UNAVAILABLE;
            default:
                // FAILED: see the logs of the job; running the same day again continues from where it stopped
                return WebEndpointResponse.STATUS_INTERNAL_SERVER_ERROR;
        }
    }

    private static WebEndpointResponse<Object> error(int status, String message) {
        Map<String, String> body = Collections.singletonMap("message", message);
        return new WebEndpointResponse<>(body, status);
    }
}
