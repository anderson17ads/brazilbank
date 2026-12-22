package br.com.anderson17ads.brazilbank.application.usecase.auth.refresh;

import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;

public interface RefreshAccessTokenUseCase {
    /**
     * Uses the refresh token and gives a new access token, with the next refresh token of the session.
     */
    AuthTokens execute(RefreshAccessTokenCommand command);
}
