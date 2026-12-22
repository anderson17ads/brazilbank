package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.SecureRandom;

/**
 * Eight random digits: easy to type from an e-mail, and, with 5 tries per code, a guess has 1 chance in 20 million.
 * Hashed with the password encoder (BCrypt), not SHA-256: 100 million codes are hashed with SHA-256 in under a second,
 * so a fast hash would give the code away to whoever read the table before it expired.
 */
public class RandomPasswordResetCodesAdapter implements PasswordResetCodes {
    static final int DIGITS = 8;
    private static final int BOUND = (int) Math.pow(10, DIGITS);

    private final SecureRandom random = new SecureRandom();
    private final PasswordEncoder passwordEncoder;

    public RandomPasswordResetCodesAdapter(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String generate() {
        return String.format("%0" + DIGITS + "d", random.nextInt(BOUND));
    }

    @Override
    public String hash(String code) {
        return passwordEncoder.encode(code);
    }

    @Override
    public boolean matches(String code, String hash) {
        return code != null && passwordEncoder.matches(code, hash);
    }
}
