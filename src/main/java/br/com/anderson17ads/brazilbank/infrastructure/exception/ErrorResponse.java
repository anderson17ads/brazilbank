package br.com.anderson17ads.brazilbank.infrastructure.exception;

import java.time.Instant;
import java.util.List;

/**
 * The body of every error of the API. The timestamp is the moment the response is created.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String message,
        List<ValidationError> errors
) {
    public ErrorResponse(int status, String message, List<ValidationError> errors) {
        this(Instant.now(), status, message, errors);
    }

    public ErrorResponse(int status, String message) {
        this(status, message, List.of());
    }
}
