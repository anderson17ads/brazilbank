package br.com.anderson17ads.brazilbank.adapters.inbound.dto.job;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * A run of a job asked by hand. status is the one of Spring Batch: STARTING and STARTED (running), COMPLETED or
 * FAILED; when no run was created, COMPLETED (the day already finished), STARTED (running elsewhere) or UNKNOWN
 * (could not start). Fields without a value are left out (e.g. ended_at of a run that has not ended).
 */
@Getter
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobRunResponse {
    private final String job;
    private final String date;

    @JsonProperty("execution_id")
    private final Long executionId;

    private final String status;

    @JsonProperty("started_at")
    private final String startedAt;

    @JsonProperty("ended_at")
    private final String endedAt;
}
