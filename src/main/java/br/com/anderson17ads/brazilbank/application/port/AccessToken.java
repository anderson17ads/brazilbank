package br.com.anderson17ads.brazilbank.application.port;

import java.time.Duration;

/**
 * Proof that the customer logged in, sent by the client in the next requests.
 */
public class AccessToken {
    private final String value;
    private final Duration expiration;

    public AccessToken(String value, Duration expiration) {
        this.value = value;
        this.expiration = expiration;
    }

    public String getValue() {
        return value;
    }

    public Duration getExpiration() {
        return expiration;
    }
}
