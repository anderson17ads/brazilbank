package br.com.anderson17ads.brazilbank.application.usecase.auth;

import br.com.anderson17ads.brazilbank.application.port.AccessToken;

/**
 * What a login or a refresh gives the client: a short access token, sent in every request, and the refresh token
 * that gets the next one.
 *
 * @param deviceToken only from a login: what the device sends with its next logins, so that the lock of the e-mail
 *                    does not keep the customer out of it (null in a refresh)
 */
public record AuthTokens(
        AccessToken accessToken,
        String refreshToken,
        String deviceToken
) {
    /**
     * The tokens of a refresh, which does not involve the device.
     */
    public AuthTokens(AccessToken accessToken, String refreshToken) {
        this(accessToken, refreshToken, null);
    }

    /**
     * Without this, the record would print every component, including the tokens, wherever the object is logged.
     */
    @Override
    public String toString() {
        return "AuthTokens[accessToken=" + accessToken + ", refreshToken=***, deviceToken=***]";
    }
}
