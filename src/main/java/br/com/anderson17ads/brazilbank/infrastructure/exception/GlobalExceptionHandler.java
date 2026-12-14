package br.com.anderson17ads.brazilbank.infrastructure.exception;

import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.exception.DomainException;
import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.validation.Path;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Map<String, String> EXPECTED_TYPES = new HashMap<>();
    static {
        EXPECTED_TYPES.put("LocalDate", "format yyyy-MM-dd");
        EXPECTED_TYPES.put("BigDecimal", "numeric format (e.g., 100.50)");
        EXPECTED_TYPES.put("UUID", "valid UUID format (xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx)");
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFoundException(NotFoundException e) {
        return buildDomainErrorResponse(e, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCredentialsException(InvalidCredentialsException e) {
        return buildDomainErrorResponse(e, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponse> handleDomainException(DomainException e) {
        return buildDomainErrorResponse(e, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLockingFailureException(OptimisticLockingFailureException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "The resource was modified by another operation. Please retry.",
                Collections.emptyList()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "The request conflicts with data that already exists.",
                Collections.emptyList()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    private static ResponseEntity<ErrorResponse> buildDomainErrorResponse(DomainException e, HttpStatus status) {
        return ResponseEntity
                .status(status)
                .body(ErrorMapper.toResponse(e, status));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        String requiredType = e.getRequiredType() != null
                ? e.getRequiredType().getSimpleName()
                : "unknown";

        String message = String.format(
                "Invalid value for parameter '%s'. Expected type is %s.",
                e.getName(),
                EXPECTED_TYPES.getOrDefault(requiredType, requiredType)
        );

        ErrorResponse response = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                message,
                Collections.emptyList()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingRequestHeaderException(MissingRequestHeaderException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                String.format("Header '%s' is required.", e.getHeaderName()),
                Collections.emptyList()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException e) {
        List<ValidationError> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> new ValidationError(err.getField(), err.getDefaultMessage()))
                .collect(Collectors.toList());

        ErrorResponse response = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                errors
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolationException(ConstraintViolationException e) {
        List<ValidationError> errors = e.getConstraintViolations()
                .stream()
                .map(violation -> new ValidationError(parameterName(violation), violation.getMessage()))
                .collect(Collectors.toList());

        ErrorResponse response = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                errors
        );

        return ResponseEntity.badRequest().body(response);
    }

    /**
     * The violation path looks like "listTransactions.size": the last node is the parameter name.
     */
    private static String parameterName(ConstraintViolation<?> violation) {
        String name = null;
        for (Path.Node node : violation.getPropertyPath()) {
            name = node.getName();
        }
        return name;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        Throwable cause = e.getCause();

        if (cause instanceof InvalidFormatException) {
            InvalidFormatException invalidFormat = (InvalidFormatException) cause;

            String message = buildInvalidFormatMessage(invalidFormat);

            ErrorResponse errorResponse = new ErrorResponse(
                    HttpStatus.BAD_REQUEST.value(),
                    message,
                    Collections.emptyList()
            );

            return ResponseEntity.badRequest().body(errorResponse);
        }

        ErrorResponse errorResponse = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Malformed JSON request",
                Collections.emptyList()
        );

        return ResponseEntity.badRequest().body(errorResponse);
    }

    private static String buildInvalidFormatMessage(InvalidFormatException invalidFormat) {
        String fieldName = invalidFormat.getPath().isEmpty()
                ? "unknow"
                : invalidFormat.getPath().get(0).getFieldName();

        Class<?> targetClass = invalidFormat.getTargetType();

        if (targetClass != null && targetClass.isEnum()) {
            return String.format(
                    "Invalid value for field '%s'. Expected one of %s.",
                    fieldName,
                    Arrays.toString(targetClass.getEnumConstants())
            );
        }

        String targetType = targetClass != null
                ? targetClass.getSimpleName()
                : "unknow";

        String expectedTargetType = EXPECTED_TYPES.getOrDefault(targetType, targetType);

        return String.format(
                "Invalid value for field '%s'. Expected type is %s.",
                fieldName,
                expectedTargetType
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception e) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .body(ErrorMapper.toResponse(e));
    }
}
