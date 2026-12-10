package br.com.anderson17ads.brazilbank.infrastructure.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;
import br.com.anderson17ads.brazilbank.domain.exception.ErrorResponse;
import org.springframework.http.HttpStatus;

public class ErrorMapper {
    public static ErrorResponse toResponse(DomainException e) {
        return new ErrorResponse(e.getStatus(), e.getMessage());
    }

    public static ErrorResponse toResponse(Exception e) {
        return new ErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Unexpected error: " + e.getMessage()
        );
    }
}
