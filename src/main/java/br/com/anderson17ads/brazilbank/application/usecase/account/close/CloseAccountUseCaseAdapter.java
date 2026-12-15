package br.com.anderson17ads.brazilbank.application.usecase.account.close;

import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;

import java.util.UUID;

public class CloseAccountUseCaseAdapter implements CloseAccountUseCase {
    private final AccountRepository accountRepository;
    private final CheckAccountOwnerPolicy checkAccountOwnerPolicy;
    private final UnitOfWork unitOfWork;

    public CloseAccountUseCaseAdapter(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.checkAccountOwnerPolicy = checkAccountOwnerPolicy;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void execute(CloseAccountCommand command) {
        checkAccountOwnerPolicy.validate(command.getAccountId(), command.getCustomerId());

        unitOfWork.execute(() -> close(command.getAccountId()));
    }

    private Account close(UUID accountId) {
        // Locked like deposits and withdrawals: a deposit arriving at the same time waits
        // and then finds the account closed, instead of putting money into it after the check.
        Account account = accountRepository.findByIdWithLock(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));

        account.close();
        return accountRepository.save(account);
    }
}
