package br.com.anderson17ads.brazilbank.adapters.inbound.dto.job;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * How a job run asked by hand ended. status is the one of Spring Batch: COMPLETED, FAILED, STARTED (running
 * elsewhere) or UNKNOWN (could not start).
 */
@Getter
@AllArgsConstructor
public class JobRunResponse {
    private final String job;
    private final String date;
    private final String status;
}
