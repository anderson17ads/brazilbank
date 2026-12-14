package br.com.anderson17ads.brazilbank.domain.account;

import java.util.Objects;

/**
 * The number that identifies an account to its holder: 10 digits plus a Luhn (mod 10) check digit,
 * e.g. 0000000001-8. The check digit catches typos such as a wrong digit or two swapped digits.
 * Immutable and compared by value.
 */
public final class AccountNumber {
    private static final int NUMBER_DIGITS = 10;
    private static final long MAX_SEQUENCE = 9_999_999_999L;
    private static final String NUMBER_FORMAT = "%0" + NUMBER_DIGITS + "d";
    private static final String CHECK_DIGIT_SEPARATOR = "-";

    private final String value;

    private AccountNumber(String value) {
        this.value = value;
    }

    /**
     * Creates the number of a new account from its position in the account number sequence.
     */
    public static AccountNumber fromSequence(long sequence) {
        if (sequence < 1 || sequence > MAX_SEQUENCE) {
            throw new IllegalArgumentException(
                    String.format("Account number sequence must be between 1 and %d: %d", MAX_SEQUENCE, sequence)
            );
        }
        String number = String.format(NUMBER_FORMAT, sequence);
        return new AccountNumber(number + CHECK_DIGIT_SEPARATOR + checkDigit(number));
    }

    /**
     * Rebuilds a number that was already assigned (e.g. loaded from the database). The format is not
     * checked: accounts opened before the current format keep their old numbers (e.g. f9ddb9ca-c).
     */
    public static AccountNumber restore(String value) {
        return new AccountNumber(Objects.requireNonNull(value, "Account number value is required"));
    }

    private static int checkDigit(String digits) {
        int sum = 0;
        boolean doubleDigit = true;

        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = Character.getNumericValue(digits.charAt(i));
            if (doubleDigit) {
                digit = digit * 2;
                if (digit > 9) {
                    digit = digit - 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }

        return (10 - sum % 10) % 10;
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AccountNumber)) {
            return false;
        }
        return this.value.equals(((AccountNumber) other).value);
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
