package br.com.anderson17ads.brazilbank.adapters.inbound.dto.job;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A run of a job asked by hand. status is the one of Spring Batch: STARTING and STARTED (running), COMPLETED or
 * FAILED; when no run was created, COMPLETED (the day already finished), STARTED (running elsewhere) or UNKNOWN
 * (could not start). Fields without a value are left out (e.g. ended_at of a run that has not ended).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record JobRunResponse(
        String job,
        String date,

        @JsonProperty("execution_id")
        Long executionId,
        String status,

        @JsonProperty("started_at")
        String startedAt,

        @JsonProperty("ended_at")
        String endedAt
) {
}
