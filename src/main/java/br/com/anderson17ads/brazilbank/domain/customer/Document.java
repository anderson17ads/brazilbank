package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A customer's CPF (Brazilian individual taxpayer number), always kept as its 11 digits, so that
 * 529.982.247-25 and 52998224725 are the same document. Immutable and compared by value.
 * The last two digits are check digits calculated from the others, which catches typos; whether the
 * CPF was really issued, and to whom, can only be confirmed with the tax authority.
 */
public final class Document {
    private static final int BASE_DIGITS = 9;
    private static final int MODULUS = 11;
    private static final Pattern FORMAT = Pattern.compile("[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}");
    private static final Pattern PUNCTUATION = Pattern.compile("[.-]");
    private static final Pattern REPEATED_DIGIT = Pattern.compile("([0-9])\\1{10}");
    private static final Pattern CPF_PARTS = Pattern.compile("[0-9]{3}([0-9]{3})([0-9]{3})[0-9]{2}");
    private static final String MASKED_CPF = "***.$1.$2-**";
    private static final String FULL_MASK = "***";

    private final String value;

    private Document(String value) {
        this.value = value;
    }

    /**
     * Creates a document from user input, with or without punctuation, validating its check digits.
     */
    public static Document of(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidCustomerException("Customer document is required");
        }
        String trimmed = value.trim();
        String digits = PUNCTUATION.matcher(trimmed).replaceAll("");
        if (!FORMAT.matcher(trimmed).matches() || !hasValidCheckDigits(digits)) {
            throw new InvalidCustomerException("Customer document must be a valid CPF");
        }
        return new Document(digits);
    }

    /**
     * Rebuilds a document that was already registered (e.g. loaded from the database).
     * Not validated: customers registered before the CPF rule may have other kinds of documents.
     */
    public static Document restore(String value) {
        return new Document(Objects.requireNonNull(value, "Document value is required"));
    }

    private static boolean hasValidCheckDigits(String digits) {
        // 111.111.111-11 and the like satisfy the calculation, but are never issued.
        if (REPEATED_DIGIT.matcher(digits).matches()) {
            return false;
        }
        String base = digits.substring(0, BASE_DIGITS);
        String withFirstDigit = base + checkDigit(base);
        return digits.equals(withFirstDigit + checkDigit(withFirstDigit));
    }

    /**
     * Modulo 11, with weights decreasing to 2 (10..2 for the first check digit, 11..2 for the second).
     */
    private static int checkDigit(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            int weight = digits.length() + 1 - i;
            sum += Character.getNumericValue(digits.charAt(i)) * weight;
        }
        int remainder = sum % MODULUS;
        return remainder < 2 ? 0 : MODULUS - remainder;
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Document)) {
            return false;
        }
        return this.value.equals(((Document) other).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    /**
     * Masked (***.982.247-**): a CPF is personal data and must not leak into logs or error messages by accident.
     */
    @Override
    public String toString() {
        Matcher cpf = CPF_PARTS.matcher(value);
        return cpf.matches() ? cpf.replaceFirst(MASKED_CPF) : FULL_MASK;
    }
}
