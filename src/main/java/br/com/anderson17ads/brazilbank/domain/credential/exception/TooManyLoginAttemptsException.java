package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;

import java.time.Duration;

/**
 * The same answer for any e-mail, customer or not, so the lock reveals nothing about who is a customer.
 */
public class TooManyLoginAttemptsException extends DomainException {
    private final Duration retryAfter;

    public TooManyLoginAttemptsException(Duration retryAfter) {
        super("Too many failed login attempts. Try again later.");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
