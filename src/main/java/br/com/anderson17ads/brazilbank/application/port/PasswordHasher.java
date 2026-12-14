package br.com.anderson17ads.brazilbank.application.port;

import br.com.anderson17ads.brazilbank.domain.credential.Password;

/**
 * Turns passwords into hashes that cannot be turned back, slow on purpose to make guessing expensive.
 */
public interface PasswordHasher {
    String hash(Password password);

    boolean matches(String rawPassword, String hash);
}
