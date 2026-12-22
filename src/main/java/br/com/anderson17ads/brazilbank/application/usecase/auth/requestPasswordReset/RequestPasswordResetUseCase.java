package br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset;

import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;

public interface RequestPasswordResetUseCase {
    /**
     * Sends a code to the e-mail, if it belongs to a customer. Says nothing either way.
     */
    void execute(RequestPasswordResetCommand command);
}
