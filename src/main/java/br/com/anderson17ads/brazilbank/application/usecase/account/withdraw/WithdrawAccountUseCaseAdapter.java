package br.com.anderson17ads.brazilbank.application.usecase.account.withdraw;

import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

public class WithdrawAccountUseCaseAdapter implements WithdrawAccountUseCase {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final UnitOfWork unitOfWork;

    public WithdrawAccountUseCaseAdapter(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Transaction execute(WithdrawAccountCommand command) {
        return unitOfWork.execute(() -> withdraw(command));
    }

    private Transaction withdraw(WithdrawAccountCommand command) {
        Account account = accountRepository.findByIdWithLock(command.getAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.getAccountId()));

        account.withdraw(command.getAmount());
        accountRepository.save(account);

        Transaction transaction = transactionFactory.createWithdrawal(account, command.getAmount());
        return transactionRepository.save(transaction);
    }
}
