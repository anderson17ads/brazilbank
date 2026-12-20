package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

/**
 * The cursor sent by the client is not one this API produced (changed, cut or made up). Answered with 400.
 */
public class InvalidCursorException extends RuntimeException {
    public InvalidCursorException() {
        super("Invalid cursor: send back the next_cursor of the previous page, unchanged.");
    }
}
