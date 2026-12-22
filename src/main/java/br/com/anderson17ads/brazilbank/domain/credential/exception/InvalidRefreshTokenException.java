package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;

/**
 * The same answer for a token that never existed, expired, was revoked or was already used: telling them apart would
 * help whoever holds a stolen one.
 */
public class InvalidRefreshTokenException extends DomainException {
    public InvalidRefreshTokenException() {
        super("Invalid or expired refresh token. Log in again.");
    }
}
