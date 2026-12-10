package br.com.anderson17ads.brazilbank.domain.account.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

import java.util.UUID;

public class MaxAccountsPerCustomerExceededException extends BusinessRuleException {
    public MaxAccountsPerCustomerExceededException(UUID customerId, long accountCount, int maxAllowed) {
        super(String.format(
                "Customer %s already has %d accounts (limit is %d)",
                customerId,
                accountCount,
                maxAllowed
        ));
    }
}
