package br.com.anderson17ads.brazilbank.application.port;

import java.util.UUID;

public interface AccessTokenIssuer {
    /**
     * @param sessionId the session (refresh token family) the token belongs to: ending the session refuses the token
     */
    AccessToken issue(UUID customerId, UUID sessionId);
}
