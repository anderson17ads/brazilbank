package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.util.UUID;

public class InsufficientBalanceException extends BusinessRuleException {
    public InsufficientBalanceException(UUID accountId, Money balance, Money requested) {
        super(String.format(
                "Insufficient balance in account %s: requested %s, available %s",
                accountId,
                requested,
                balance
        ));
    }
}
