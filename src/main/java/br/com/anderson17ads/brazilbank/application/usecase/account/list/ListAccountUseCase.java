package br.com.anderson17ads.brazilbank.application.usecase.account.list;

import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public interface ListAccountUseCase {
    PageResult<Account> execute(ListAccountCommand command);
}
