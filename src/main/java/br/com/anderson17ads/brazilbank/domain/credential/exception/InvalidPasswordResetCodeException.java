package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;

/**
 * The same answer for a wrong code, an expired or used one, too many tries, or an e-mail that is not a customer:
 * telling them apart would reveal who is a customer, or help whoever is guessing.
 */
public class InvalidPasswordResetCodeException extends DomainException {
    public InvalidPasswordResetCodeException() {
        super("Invalid or expired code. Ask for a new one.");
    }
}
