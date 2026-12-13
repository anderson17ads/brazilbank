package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;

/**
 * Generates account numbers as a zero-padded sequential number plus a Luhn (mod 10) check digit,
 * e.g. 0000000001-8. The check digit catches typos such as a wrong digit or two swapped digits.
 */
public class AccountNumberPolicy {
    private static final int NUMBER_DIGITS = 10;
    private static final String NUMBER_FORMAT = "%0" + NUMBER_DIGITS + "d";
    private static final String CHECK_DIGIT_SEPARATOR = "-";

    private final AccountRepository accountRepository;

    public AccountNumberPolicy(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public String generate() {
        String number = String.format(NUMBER_FORMAT, accountRepository.nextAccountNumber());
        return number + CHECK_DIGIT_SEPARATOR + checkDigit(number);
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
}
