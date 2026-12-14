package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A customer's e-mail address, always in lower case and without surrounding spaces, so that
 * Maria@Example.com and maria@example.com are the same e-mail. Immutable and compared by value.
 * The format check only catches typos: whether the address really exists can only be confirmed
 * by sending a message to it.
 */
public final class Email {
    private static final int MAX_LENGTH = 254;
    private static final Pattern FORMAT =
            Pattern.compile("[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9-]+(\\.[a-z0-9-]+)+");

    private final String value;

    private Email(String value) {
        this.value = value;
    }

    /**
     * Creates an e-mail from user input, normalizing and validating it.
     */
    public static Email of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidCustomerException("Customer email is required");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH || !FORMAT.matcher(normalized).matches()) {
            throw new InvalidCustomerException("Customer email is invalid");
        }
        return new Email(normalized);
    }

    /**
     * Rebuilds an e-mail that was already registered (e.g. loaded from the database).
     * No validation here: persisted data must always be readable, even if the format rule changes later.
     */
    public static Email restore(String value) {
        return new Email(Objects.requireNonNull(value, "Email value is required"));
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Email)) {
            return false;
        }
        return this.value.equals(((Email) other).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
