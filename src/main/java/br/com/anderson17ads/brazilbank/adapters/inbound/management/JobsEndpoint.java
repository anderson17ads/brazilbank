package br.com.anderson17ads.brazilbank.adapters.inbound.management;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobHistory;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStart;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundJobMapper;
import net.logstash.logback.argument.StructuredArguments;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.boot.actuate.endpoint.SecurityContext;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.boot.actuate.endpoint.web.annotation.WebEndpoint;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Runs a job by hand and follows it:
 * <ul>
 *     <li>{@code POST /actuator/jobs/{name}}, with an optional {@code {"date": "2026-12-10"}}, starts the run and
 *     answers {@code 202} with its {@code execution_id}, without waiting for the end: the yield of millions of
 *     accounts would take longer than any client waits for an answer.</li>
 *     <li>{@code GET /actuator/jobs/{name}/{executionId}} says how that run is now (running, completed, failed).</li>
 * </ul>
 * For what the schedulers do not do alone: a yield day more than 7 days late, or a cleanup after a missed night.
 * <p>
 * It answers only on the management port, which stays in the internal network, and requires an operator's own
 * account (HTTP Basic, see OperatorSecurityConfig): network and password, not only the network. The log of each run
 * says which operator asked for it. The run goes through the same launchers as the schedulers,
 * so Spring Batch still refuses a day that already finished, and a failed day continues from where it stopped.
 */
@Component
@WebEndpoint(id = "jobs")
public class JobsEndpoint {
    private static final Logger LOGGER = LoggerFactory.getLogger(JobsEndpoint.class);

    private final Map<String, ManualJob> jobs = new LinkedHashMap<>();
    private final JobHistory history;

    public JobsEndpoint(
            SavingsYieldJobLauncher savingsYieldJobLauncher,
            CleanupJobLauncher cleanupJobLauncher,
            JobHistory history
    ) {
        // Yield: by default yesterday, and only days that already ended
        jobs.put(SavingsYieldJobLauncher.NAME, new ManualJob(SavingsYieldJobLauncher.YIELD_DATE,
                today -> today.minusDays(1), today -> today, savingsYieldJobLauncher::launchInBackground));
        // Cleanup: by default today; Spring Batch runs each day once
        jobs.put(CleanupJobLauncher.NAME, new ManualJob(CleanupJobLauncher.RUN_DATE,
                today -> today, today -> today.plusDays(1), cleanupJobLauncher::launchInBackground));
        this.history = history;
    }

    @WriteOperation
    public WebEndpointResponse<Object> run(SecurityContext operator, @Selector String name, @Nullable String date) {
        ManualJob job = jobs.get(name);
        if (job == null) {
            return unknownJob();
        }

        LocalDate today = LocalDate.now();
        LocalDate runDate;
        try {
            runDate = date == null ? job.defaultDate.apply(today) : LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            return error(WebEndpointResponse.STATUS_BAD_REQUEST, "date must be in the format yyyy-MM-dd");
        }
        LocalDate firstRefusedDate = job.firstRefusedDate.apply(today);
        if (!runDate.isBefore(firstRefusedDate)) {
            return error(WebEndpointResponse.STATUS_BAD_REQUEST, "date must be before " + firstRefusedDate + " for " + name);
        }

        JobStart start = job.launchInBackground.apply(runDate);
        // The operator in the text too (operator=maria), not only as a JSON field: it is what this line is read for
        LOGGER.info("Job run asked by hand by {}",
                StructuredArguments.kv("operator", operatorName(operator)),
                StructuredArguments.kv("job", name), StructuredArguments.kv("date", runDate.toString()),
                StructuredArguments.kv("execution_id", start.getExecutionId().orElse(null)),
                StructuredArguments.kv("status", start.getStatus().name()));
        return new WebEndpointResponse<>(InboundJobMapper.toResponse(name, runDate, start), httpStatusOf(start));
    }

    @ReadOperation
    public WebEndpointResponse<Object> findRun(@Selector String name, @Selector long executionId) {
        ManualJob job = jobs.get(name);
        if (job == null) {
            return unknownJob();
        }
        return history.findRun(name, executionId)
                .map(execution -> new WebEndpointResponse<Object>(
                        InboundJobMapper.toResponse(name, job.dateParameter, execution)))
                .orElseGet(() -> error(WebEndpointResponse.STATUS_NOT_FOUND,
                        "No run " + executionId + " of " + name));
    }

    /**
     * Who ran the job: the operator's own account, so the log answers "who did this?" without asking around.
     */
    private static String operatorName(SecurityContext operator) {
        return operator.getPrincipal() == null ? null : operator.getPrincipal().getName();
    }

    private static int httpStatusOf(JobStart start) {
        if (start.getExecutionId().isPresent()) {
            // The run was created and goes on in the background: follow it by its id
            return HttpStatus.ACCEPTED.value();
        }
        BatchStatus reason = start.getStatus();
        switch (reason) {
            case COMPLETED:
                // The day already finished before: nothing to do
                return WebEndpointResponse.STATUS_OK;
            case STARTED:
                // Another instance (or a scheduler) is running the same day: wait for it
                return HttpStatus.CONFLICT.value();
            default:
                // UNKNOWN: the run could not be created; trying again is safe
                return WebEndpointResponse.STATUS_SERVICE_UNAVAILABLE;
        }
    }

    private WebEndpointResponse<Object> unknownJob() {
        return error(WebEndpointResponse.STATUS_NOT_FOUND, "Unknown job. Known jobs: " + String.join(", ", jobs.keySet()));
    }

    private static WebEndpointResponse<Object> error(int status, String message) {
        Map<String, String> body = Collections.singletonMap("message", message);
        return new WebEndpointResponse<>(body, status);
    }

    /**
     * What differs from one job to another when run by hand.
     */
    private static final class ManualJob {
        /**
         * The job parameter that holds the day of the run
         */
        private final String dateParameter;
        private final UnaryOperator<LocalDate> defaultDate;
        /**
         * The first day the job cannot run for (e.g. today for the yield: the day has not ended)
         */
        private final UnaryOperator<LocalDate> firstRefusedDate;
        private final Function<LocalDate, JobStart> launchInBackground;

        private ManualJob(
                String dateParameter,
                UnaryOperator<LocalDate> defaultDate,
                UnaryOperator<LocalDate> firstRefusedDate,
                Function<LocalDate, JobStart> launchInBackground
        ) {
            this.dateParameter = dateParameter;
            this.defaultDate = defaultDate;
            this.firstRefusedDate = firstRefusedDate;
            this.launchInBackground = launchInBackground;
        }
    }
}
