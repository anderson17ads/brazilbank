package br.com.anderson17ads.brazilbank.infrastructure.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Answers requests without a valid token. They are refused before reaching any controller, out of reach of
 * the GlobalExceptionHandler, so this class gives them the same body as the other errors.
 */
public class UnauthorizedEntryPoint implements AuthenticationEntryPoint {
    private static final String MESSAGE = "Missing, invalid or expired access token";

    /** Sets the status and the standard WWW-Authenticate header. */
    private final AuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    private final ObjectMapper objectMapper;

    public UnauthorizedEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException, ServletException {
        bearerEntryPoint.commence(request, response, exception);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getOutputStream(), new ErrorResponse(HttpStatus.UNAUTHORIZED.value(), MESSAGE)
        );
    }
}
