package br.com.anderson17ads.brazilbank.domain.transfer.exception;

import br.com.anderson17ads.brazilbank.domain.exception.BusinessRuleException;

public class InvalidTransferException extends BusinessRuleException {
    public InvalidTransferException(String message) {
        super(message);
    }
}
