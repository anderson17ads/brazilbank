package br.com.anderson17ads.brazilbank.application.port;

/**
 * The secret part of a refresh token: what the client keeps, and what is kept in its place.
 */
public interface RefreshTokenSecrets {
    /**
     * A new random secret, given to the client once.
     */
    String generate();

    /**
     * What is kept in place of the secret. The same secret always gives the same hash, so the token is found by it.
     */
    String hash(String secret);
}
