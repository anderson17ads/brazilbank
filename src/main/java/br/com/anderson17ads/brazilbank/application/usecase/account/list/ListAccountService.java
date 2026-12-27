package br.com.anderson17ads.brazilbank.application.usecase.account.list;

import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public class ListAccountService implements ListAccountUseCase {
    private final AccountRepository accountRepository;

    public ListAccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public PageResult<Account> execute(ListAccountCommand command) {
        return accountRepository.findByCustomerId(command.customerId(), command.page(), command.size());
    }
}
