package br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible;

import br.com.anderson17ads.brazilbank.application.command.account.ListYieldEligibleAccountsCommand;

import java.util.List;
import java.util.UUID;

public interface ListYieldEligibleAccountsUseCase {
    /**
     * One page of ids of the accounts that may earn the yield of the day, in id order. An empty list means the end.
     */
    List<UUID> execute(ListYieldEligibleAccountsCommand command);
}
