package br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword;

import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;

public interface ChangePasswordUseCase {
    void execute(ChangePasswordCommand command);
}
