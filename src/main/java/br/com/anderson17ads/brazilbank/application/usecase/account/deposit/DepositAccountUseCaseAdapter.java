package br.com.anderson17ads.brazilbank.application.usecase.account.deposit;

import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

public class DepositAccountUseCaseAdapter implements DepositAccountUseCase {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final UnitOfWork unitOfWork;

    public DepositAccountUseCaseAdapter(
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
    public Transaction execute(DepositAccountCommand command) {
        return unitOfWork.execute(() -> deposit(command));
    }

    private Transaction deposit(DepositAccountCommand command) {
        Account account = accountRepository.findByIdWithLock(command.getAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.getAccountId()));

        account.deposit(command.getAmount());
        accountRepository.save(account);

        Transaction transaction = transactionFactory.createDeposit(account, command.getAmount());
        return transactionRepository.save(transaction);
    }
}
