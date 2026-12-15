package br.com.anderson17ads.brazilbank.application.usecase.account.close;

import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;

public interface CloseAccountUseCase {
    void execute(CloseAccountCommand command);
}
