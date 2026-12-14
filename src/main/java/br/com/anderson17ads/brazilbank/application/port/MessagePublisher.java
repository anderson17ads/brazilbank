package br.com.anderson17ads.brazilbank.application.port;

import java.util.List;

public interface MessagePublisher {
    /**
     * Returns only after the broker confirms it has stored every message; throws otherwise.
     */
    void publish(List<OutboxMessage> messages);
}
