package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class SamePasswordException extends BusinessRuleException {
    public SamePasswordException() {
        super("New password must be different from the current one");
    }
}
