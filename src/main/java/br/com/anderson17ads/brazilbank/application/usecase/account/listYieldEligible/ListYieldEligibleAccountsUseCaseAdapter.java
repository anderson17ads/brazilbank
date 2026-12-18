package br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible;

import br.com.anderson17ads.brazilbank.application.command.account.ListYieldEligibleAccountsCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;

import java.util.List;
import java.util.UUID;

/**
 * Only ids, not whole accounts: each account is loaded again, with a lock, when its yield is paid.
 * Reading without a lock here keeps the list cheap; the payment checks everything again.
 */
public class ListYieldEligibleAccountsUseCaseAdapter implements ListYieldEligibleAccountsUseCase {
    private final AccountRepository accountRepository;

    public ListYieldEligibleAccountsUseCaseAdapter(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public List<UUID> execute(ListYieldEligibleAccountsCommand command) {
        return accountRepository.findYieldEligibleIds(command.getYieldDate(), command.getAfterId(), command.getSize());
    }
}
