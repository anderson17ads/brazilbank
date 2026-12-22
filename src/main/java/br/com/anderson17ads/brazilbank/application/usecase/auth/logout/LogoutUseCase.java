package br.com.anderson17ads.brazilbank.application.usecase.auth.logout;

import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;

public interface LogoutUseCase {
    /**
     * Ends the session of the refresh token. An unknown or already ended one changes nothing.
     */
    void execute(LogoutCommand command);
}
