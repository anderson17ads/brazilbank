package br.com.anderson17ads.brazilbank.application.usecase.outbox.backlog;

import br.com.anderson17ads.brazilbank.application.port.OutboxBacklog;

public interface GetOutboxBacklogUseCase {
    /**
     * How many events are waiting to be sent, and since when.
     */
    OutboxBacklog execute();
}
