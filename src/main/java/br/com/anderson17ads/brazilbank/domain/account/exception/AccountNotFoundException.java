package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;

import java.util.UUID;

public class AccountNotFoundException extends NotFoundException {
    public AccountNotFoundException(UUID accountId) {
        super(String.format("Account %s not found", accountId));
    }
}
