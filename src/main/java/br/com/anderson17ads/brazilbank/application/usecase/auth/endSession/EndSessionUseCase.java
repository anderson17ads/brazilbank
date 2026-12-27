package br.com.anderson17ads.brazilbank.application.usecase.auth.endSession;

import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;

/**
 * Ends one session of the logged-in customer (for example, of a lost phone), without its refresh token: the
 * logout of another device.
 */
public interface EndSessionUseCase {
    void execute(EndSessionCommand command);
}
