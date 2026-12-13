package br.com.anderson17ads.brazilbank.domain.transfer.exception;

import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;

import java.util.UUID;

public class TransferNotFoundException extends NotFoundException {
    public TransferNotFoundException(UUID transferId) {
        super(String.format("Transfer %s not found", transferId));
    }
}
