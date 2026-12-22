package br.com.anderson17ads.brazilbank.application.port;

/**
 * The codes that prove, in a password reset, that the person reads the customer's e-mail.
 */
public interface PasswordResetCodes {
    /**
     * A new random code, short enough to be typed.
     */
    String generate();

    /**
     * What is kept in place of the code.
     */
    String hash(String code);

    boolean matches(String code, String hash);
}
