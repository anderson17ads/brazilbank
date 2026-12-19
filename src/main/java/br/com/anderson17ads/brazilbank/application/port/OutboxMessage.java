package br.com.anderson17ads.brazilbank.application.port;

import java.util.UUID;

/**
 * An event recorded in the outbox, ready to be sent: the payload is already in the format other systems read.
 */
public class OutboxMessage {
    private final UUID id;
    private final String type;
    private final String payload;
    private final String traceParent;

    public OutboxMessage(UUID id, String type, String payload, String traceParent) {
        this.id = id;
        this.type = type;
        this.payload = payload;
        this.traceParent = traceParent;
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

    /**
     * Opaque to the application: the adapters record it with the event and use it to continue the same trace when
     * sending. May be null.
     */
    public String getTraceParent() {
        return traceParent;
    }
}
