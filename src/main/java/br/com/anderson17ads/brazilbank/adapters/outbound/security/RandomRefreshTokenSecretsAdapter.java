package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import br.com.anderson17ads.brazilbank.application.port.RefreshTokenSecrets;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * A refresh token is 256 random bits, not a JWT: it means something only to this application, which looks it up,
 * so there is nothing to sign or to read inside it.
 * <p>
 * The hash is SHA-256, not BCrypt as for passwords. A password is short and guessable, so its hash must be slow and
 * salted. 256 random bits cannot be guessed, and an unsalted hash lets the token be found by it in the database.
 */
public class RandomRefreshTokenSecretsAdapter implements RefreshTokenSecrets {
    private static final int SECRET_BYTES = 32;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String generate() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        // URL-safe: the client may send it anywhere without escaping
        return Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    @Override
    public String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JVM", e);
        }
    }
}
