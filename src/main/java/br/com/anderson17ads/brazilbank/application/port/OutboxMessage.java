package br.com.anderson17ads.brazilbank.application.port;

import java.util.UUID;

/**
 * An event recorded in the outbox, ready to be sent: the payload is already in the format other systems read.
 */
public class OutboxMessage {
    private final UUID id;
    private final String type;
    private final String payload;

    public OutboxMessage(UUID id, String type, String payload) {
        this.id = id;
        this.type = type;
        this.payload = payload;
    }

    public UUID getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }
}
