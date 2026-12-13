package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.util.UUID;

public class InsufficientBalanceException extends BusinessRuleException {
    public InsufficientBalanceException(UUID accountId, BigDecimal balance, BigDecimal requested) {
        super(String.format(
                "Insufficient balance in account %s: requested %s, available %s",
                accountId,
                requested.toPlainString(),
                balance.toPlainString()
        ));
    }
}
