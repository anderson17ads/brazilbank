package br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword;

import br.com.anderson17ads.brazilbank.application.command.auth.ResetPasswordCommand;

public interface ResetPasswordUseCase {
    /**
     * Sets a new password, proved by the code sent to the customer's e-mail.
     */
    void execute(ResetPasswordCommand command);
}
