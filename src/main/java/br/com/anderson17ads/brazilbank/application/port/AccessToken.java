package br.com.anderson17ads.brazilbank.application.port;

import java.time.Duration;

/**
 * Proof that the customer logged in, sent by the client in the next requests.
 */
public record AccessToken(
        String value,
        Duration expiration
) {
    /**
     * Without this, the record would print every component, including value, wherever the object is logged.
     */
    @Override
    public String toString() {
        return "AccessToken[value=***, expiration=" + expiration + "]";
    }
}
