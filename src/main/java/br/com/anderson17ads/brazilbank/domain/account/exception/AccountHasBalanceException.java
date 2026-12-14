package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.util.UUID;

public class AccountHasBalanceException extends BusinessRuleException {
    public AccountHasBalanceException(UUID accountId, Money balance) {
        super(String.format(
                "Account %s cannot be closed with balance %s: withdraw or transfer it first",
                accountId,
                balance
        ));
    }
}
