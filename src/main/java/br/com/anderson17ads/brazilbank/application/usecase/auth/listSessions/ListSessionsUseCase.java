package br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions;

import br.com.anderson17ads.brazilbank.application.command.auth.ListSessionsCommand;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

/**
 * The sessions of the logged-in customer that still work: where they are logged in.
 */
public interface ListSessionsUseCase {
    PageResult<ActiveSession> execute(ListSessionsCommand command);
}
