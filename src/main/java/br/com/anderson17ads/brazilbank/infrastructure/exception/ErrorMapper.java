package br.com.anderson17ads.brazilbank.infrastructure.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;
import org.springframework.http.HttpStatus;

public class ErrorMapper {
    private static final String UNEXPECTED_ERROR_MESSAGE = "Unexpected error. Please try again later.";

    public static ErrorResponse toResponse(DomainException e, HttpStatus status) {
        return new ErrorResponse(status.value(), e.getMessage());
    }

    public static ErrorResponse toUnexpectedErrorResponse() {
        return new ErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                UNEXPECTED_ERROR_MESSAGE
        );
    }
}
