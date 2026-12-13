package br.com.anderson17ads.brazilbank.domain.transaction.exception;

import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;

import java.util.UUID;

public class TransactionNotFoundException extends NotFoundException {
    public TransactionNotFoundException(UUID accountId, UUID transactionId) {
        super(String.format("Transaction %s not found in account %s", transactionId, accountId));
    }
}
