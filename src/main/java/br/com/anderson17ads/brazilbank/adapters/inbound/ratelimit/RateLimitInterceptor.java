package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Refuses, before the controller, the requests of an address that went over the limit. The refusal is an exception,
 * so the GlobalExceptionHandler answers it in the same format as the other errors (429 with Retry-After).
 * <p>
 * Runs before the use case: a refused request does not count as a failed login of the e-mail it carried.
 */
public class RateLimitInterceptor implements HandlerInterceptor {
    private final RateLimiter rateLimiter;

    public RateLimitInterceptor(RateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        rateLimiter.tryAcquire(ClientAddress.of(request.getRemoteAddr())).ifPresent(retryAfter -> {
            throw new TooManyRequestsException(retryAfter);
        });
        return true;
    }
}
