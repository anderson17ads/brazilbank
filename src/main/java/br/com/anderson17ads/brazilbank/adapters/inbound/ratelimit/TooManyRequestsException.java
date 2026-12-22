package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import java.time.Duration;

/**
 * Not a domain exception: the limit per address protects the HTTP door, not a business rule.
 */
public class TooManyRequestsException extends RuntimeException {
    private final Duration retryAfter;

    public TooManyRequestsException(Duration retryAfter) {
        super("Too many requests from this address. Try again later.");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
