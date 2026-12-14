package br.com.anderson17ads.brazilbank.adapters.outbound.messages;

/**
 * Event names, also used as routing keys: consumers choose by them what they want to receive.
 */
public final class EventTypes {
    public static final String TRANSFER_COMPLETED = "transfer.completed";

    private EventTypes() {
    }
}
