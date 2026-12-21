package br.com.anderson17ads.brazilbank.adapters.inbound.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Gives each request an id, written in every log line of that request and returned in the X-Request-Id header.
 * With it, a customer complaint ("my transfer failed") leads straight to the log lines of that request.
 * Runs before Spring Security, so even a request refused with 401 gets an id and an access log line.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "request_id";

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestIdFilter.class);

    /**
     * An id chosen by the caller (e.g. a gateway) is kept only if it is short and simple: anything else could
     * forge log lines (line breaks) or fill the logs.
     */
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {
        String requestId = requestIdOf(request);
        long startedAt = System.nanoTime();

        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            logAccess(request, response, startedAt);
            // The thread goes back to the pool and will serve another request: the id must not leak into it.
            MDC.remove(MDC_KEY);
        }
    }

    private static String requestIdOf(HttpServletRequest request) {
        String received = request.getHeader(HEADER);
        if (received != null && VALID_ID.matcher(received).matches()) {
            return received;
        }
        return UUID.randomUUID().toString();
    }

    /**
     * Only the path: the query string and the body may carry personal data.
     */
    private static void logAccess(HttpServletRequest request, HttpServletResponse response, long startedAt) {
        long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
        LOGGER.info("{} {} {} {}",
                kv("method", request.getMethod()),
                kv("path", request.getRequestURI()),
                kv("status", response.getStatus()),
                kv("duration_ms", durationMs));
    }
}
