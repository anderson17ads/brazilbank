package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;

public interface LoginUseCase {
    /**
     * Checks the password and starts a session: a short access token and the refresh token that renews it.
     */
    AuthTokens execute(LoginCommand command);
}
