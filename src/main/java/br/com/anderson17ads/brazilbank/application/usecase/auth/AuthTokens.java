package br.com.anderson17ads.brazilbank.application.usecase.auth;

import br.com.anderson17ads.brazilbank.application.port.AccessToken;

/**
 * What a login or a refresh gives the client: a short access token, sent in every request, and the refresh token
 * that gets the next one.
 */
public record AuthTokens(
        AccessToken accessToken,
        String refreshToken
) {
    /**
     * Without this, the record would print every component, including refreshToken, wherever the object is logged.
     */
    @Override
    public String toString() {
        return "AuthTokens[accessToken=" + accessToken + ", refreshToken=***]";
    }
}
