package br.com.anderson17ads.brazilbank.application.port;

import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;

/**
 * Keeps events to be announced to other parts of the system later, without making the transfer wait.
 * Must be called inside the same UnitOfWork as the transfer: both are recorded, or neither is.
 */
public interface TransferEventOutbox {
    void add(TransferCompletedEvent event);
}
