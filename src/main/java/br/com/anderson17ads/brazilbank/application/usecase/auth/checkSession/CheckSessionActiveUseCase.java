package br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession;

import java.util.UUID;

public interface CheckSessionActiveUseCase {
    /**
     * Asked in every request with an access token: an access token cannot be cancelled, but its session can.
     *
     * @return false when the session was ended (logout, password change or reset, reuse of a refresh token)
     */
    boolean execute(UUID sessionId);
}
