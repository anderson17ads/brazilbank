package br.com.anderson17ads.brazilbank.application.usecase.account.close;

import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;

import java.util.UUID;

public class CloseAccountUseCaseAdapter implements CloseAccountUseCase {
    private final AccountRepository accountRepository;
    private final UnitOfWork unitOfWork;

    public CloseAccountUseCaseAdapter(AccountRepository accountRepository, UnitOfWork unitOfWork) {
        this.accountRepository = accountRepository;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void execute(UUID accountId) {
        unitOfWork.execute(() -> close(accountId));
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
