package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;

public interface LoginUseCase {
    AccessToken execute(LoginCommand command);
}
