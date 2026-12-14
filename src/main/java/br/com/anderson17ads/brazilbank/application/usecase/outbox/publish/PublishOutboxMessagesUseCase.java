package br.com.anderson17ads.brazilbank.application.usecase.outbox.publish;

public interface PublishOutboxMessagesUseCase {
    /**
     * Sends the next batch of pending messages.
     *
     * @return how many were sent (zero when there is nothing left)
     */
    int execute();
}
