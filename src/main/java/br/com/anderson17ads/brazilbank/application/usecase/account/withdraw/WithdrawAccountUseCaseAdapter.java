package br.com.anderson17ads.brazilbank.application.usecase.account.withdraw;

import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

import java.util.UUID;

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
        // Converted before opening the transaction: an invalid amount fails without locking the account.
        Money amount = Money.of(command.getAmount());
        return unitOfWork.execute(() -> withdraw(command.getAccountId(), amount));
    }

    private Transaction withdraw(UUID accountId, Money amount) {
        Account account = accountRepository.findByIdWithLock(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));

        account.withdraw(amount);
        accountRepository.save(account);

        Transaction transaction = transactionFactory.createWithdrawal(account, amount);
        return transactionRepository.save(transaction);
    }
}
