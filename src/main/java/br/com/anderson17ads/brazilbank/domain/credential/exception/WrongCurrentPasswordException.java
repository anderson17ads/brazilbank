package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

/**
 * Not 401: the token is fine, only the password typed to confirm the change is wrong. A 401 would make the client
 * think the session ended.
 */
public class WrongCurrentPasswordException extends BusinessRuleException {
    public WrongCurrentPasswordException() {
        super("Current password is wrong");
    }
}
