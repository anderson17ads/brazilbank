package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

import java.util.UUID;

public class AccountClosedException extends BusinessRuleException {
    public AccountClosedException(UUID accountId) {
        super(String.format("Account %s is closed", accountId));
    }
}
