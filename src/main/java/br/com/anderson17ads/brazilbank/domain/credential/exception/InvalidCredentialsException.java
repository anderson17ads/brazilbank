package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.DomainException;

/**
 * Says only that the login failed: telling whether the e-mail or the password was wrong would let
 * anyone discover who is a customer.
 */
public class InvalidCredentialsException extends DomainException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
