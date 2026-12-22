package br.com.anderson17ads.brazilbank.infrastructure.exception;

import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InvalidCursorException;
import br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit.TooManyRequestsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidRefreshTokenException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import br.com.anderson17ads.brazilbank.domain.exception.DomainException;
import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;
import tools.jackson.databind.exc.InvalidFormatException;
import org.springframework.dao.DataIntegrityViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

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

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRefreshTokenException(InvalidRefreshTokenException e) {
        return buildDomainErrorResponse(e, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Retry-After tells the client, in seconds, when it may try again.
     */
    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<ErrorResponse> handleTooManyLoginAttemptsException(TooManyLoginAttemptsException e) {
        return tooManyRequests(e.getRetryAfter(), ErrorMapper.toResponse(e, HttpStatus.TOO_MANY_REQUESTS));
    }

    /**
     * Too many requests from one client address (RateLimitInterceptor), whatever e-mail they carried.
     */
    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> handleTooManyRequestsException(TooManyRequestsException e) {
        return tooManyRequests(e.getRetryAfter(), new ErrorResponse(HttpStatus.TOO_MANY_REQUESTS.value(), e.getMessage()));
    }

    private static ResponseEntity<ErrorResponse> tooManyRequests(Duration retryAfter, ErrorResponse body) {
        // Rounded up: answering 0 would invite the client to try again right away
        long retryAfterSeconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);

        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds))
                .body(body);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponse> handleDomainException(DomainException e) {
        return buildDomainErrorResponse(e, HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLockingFailureException(OptimisticLockingFailureException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "The resource was modified by another operation. Please retry.",
                List.of()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "The request conflicts with data that already exists.",
                List.of()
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
                List.of()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(InvalidCursorException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCursorException(InvalidCursorException e) {
        return ResponseEntity.badRequest().body(new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                e.getMessage(),
                List.of()
        ));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingRequestHeaderException(MissingRequestHeaderException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                String.format("Header '%s' is required.", e.getHeaderName()),
                List.of()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException e) {
        List<ValidationError> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> new ValidationError(err.getField(), err.getDefaultMessage()))
                .toList();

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
                .toList();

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

        if (cause instanceof InvalidFormatException invalidFormat) {
            String message = buildInvalidFormatMessage(invalidFormat);

            ErrorResponse errorResponse = new ErrorResponse(
                    HttpStatus.BAD_REQUEST.value(),
                    message,
                    List.of()
            );

            return ResponseEntity.badRequest().body(errorResponse);
        }

        ErrorResponse errorResponse = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Malformed JSON request",
                List.of()
        );

        return ResponseEntity.badRequest().body(errorResponse);
    }

    private static String buildInvalidFormatMessage(InvalidFormatException invalidFormat) {
        String fieldName = invalidFormat.getPath().isEmpty()
                ? "unknow"
                : invalidFormat.getPath().get(0).getPropertyName();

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

    /**
     * Without this handler, the generic one below would catch the exception and answer 500 for a mistake of the caller.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e
    ) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.METHOD_NOT_ALLOWED.value(),
                String.format("Method %s is not supported by this endpoint.", e.getMethod())
        );

        HttpHeaders headers = new HttpHeaders();
        if (e.getSupportedHttpMethods() != null) {
            headers.setAllow(e.getSupportedHttpMethods());
        }

        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(headers).body(response);
    }

    /**
     * A path that no endpoint answers. Since Spring Framework 6.1 this is an exception (before, Spring Boot answered
     * with its own error page); without this handler, the generic one below would answer 500.
     */
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleNoHandlerFoundException(HttpServletRequest request) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                String.format("No endpoint %s %s.", request.getMethod(), request.getRequestURI())
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException e) {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                String.format("Content-Type '%s' is not supported. Use '%s'.",
                        e.getContentType(), MediaType.APPLICATION_JSON_VALUE)
        );

        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(response);
    }

    /**
     * The details of an unexpected error go to the log, never to the response: they may reveal tables, classes or data.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception e) {
        LOGGER.error("Unexpected error while handling the request", e);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .body(ErrorMapper.toUnexpectedErrorResponse());
    }
}
