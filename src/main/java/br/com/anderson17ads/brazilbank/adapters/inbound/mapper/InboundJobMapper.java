package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.JobStart;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.job.JobRunResponse;
import org.springframework.batch.core.JobExecution;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * Turns the runs of Spring Batch into the answers of the jobs endpoint.
 */
public final class InboundJobMapper {

    private InboundJobMapper() {
    }

    public static JobRunResponse toResponse(String job, LocalDate date, JobStart start) {
        return new JobRunResponse(job, date.toString(), start.getExecutionId().orElse(null), start.getStatus().name(),
                null, null);
    }

    /**
     * @param dateParameter the job parameter that holds the day of the run (e.g. yieldDate)
     */
    public static JobRunResponse toResponse(String job, String dateParameter, JobExecution execution) {
        return new JobRunResponse(job, execution.getJobParameters().getString(dateParameter), execution.getId(),
                execution.getStatus().name(), toText(execution.getStartTime()), toText(execution.getEndTime()));
    }

    // Spring Batch 4 still uses java.util.Date; the API shows local date-times, like the rest of the bank
    private static String toText(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()).toString();
    }
}
