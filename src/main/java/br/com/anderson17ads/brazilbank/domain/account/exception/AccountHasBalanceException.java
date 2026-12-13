package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.util.UUID;

public class AccountHasBalanceException extends BusinessRuleException {
    public AccountHasBalanceException(UUID accountId, BigDecimal balance) {
        super(String.format(
                "Account %s cannot be closed with balance %s: withdraw or transfer it first",
                accountId,
                balance.toPlainString()
        ));
    }
}
