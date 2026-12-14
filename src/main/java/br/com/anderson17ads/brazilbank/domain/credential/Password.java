package br.com.anderson17ads.brazilbank.domain.credential;

import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordException;

import java.nio.charset.StandardCharsets;

/**
 * A password chosen by the customer, as typed. Exists only until it is hashed: it is never stored.
 */
public final class Password {
    private static final int MIN_LENGTH = 8;
    /**
     * BCrypt ignores everything after 72 bytes: accepting more would make part of the password useless.
     */
    private static final int MAX_BYTES = 72;
    private static final String MASK = "***";

    private final String value;

    private Password(String value) {
        this.value = value;
    }

    public static Password of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidPasswordException("Password is required");
        }
        if (value.length() < MIN_LENGTH) {
            throw new InvalidPasswordException(
                    String.format("Password must have at least %d characters", MIN_LENGTH)
            );
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidPasswordException(String.format("Password must have at most %d bytes", MAX_BYTES));
        }
        return new Password(value);
    }

    public String getValue() {
        return value;
    }

    /**
     * Masked, so that a password never leaks into logs or error messages by accident.
     */
    @Override
    public String toString() {
        return MASK;
    }
}
