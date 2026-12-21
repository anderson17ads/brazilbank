package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;

/**
 * Turns a list position (statement, notifications) into the text the client sends back, and back again. Opaque on
 * purpose: the client only returns what it received, so the format can change without breaking anyone.
 *
 * <p>Not a secret, nor signed: a forged cursor only moves the start of the page inside a list the client is already
 * allowed to read.
 */
public final class PageCursorCodec {
    private static final String SEPARATOR = "_";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private PageCursorCodec() {
    }

    public static String encode(PageCursor cursor) {
        String raw = cursor.getCreatedAt() + SEPARATOR + cursor.getId();
        return ENCODER.encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static PageCursor decode(String cursor) {
        try {
            String raw = new String(DECODER.decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split(SEPARATOR, -1);
            if (parts.length != 2) {
                throw new InvalidCursorException();
            }
            return PageCursor.of(LocalDateTime.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new InvalidCursorException();
        }
    }
}
