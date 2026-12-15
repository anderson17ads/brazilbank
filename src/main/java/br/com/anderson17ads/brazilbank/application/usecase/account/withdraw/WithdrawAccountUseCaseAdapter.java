package br.com.anderson17ads.brazilbank.application.usecase.account.withdraw;

import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;

import java.util.Optional;
import java.util.UUID;

public class WithdrawAccountUseCaseAdapter implements WithdrawAccountUseCase {
    private final AccountRepository accountRepository;
    private final CheckAccountOwnerPolicy checkAccountOwnerPolicy;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final UnitOfWork unitOfWork;

    public WithdrawAccountUseCaseAdapter(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.checkAccountOwnerPolicy = checkAccountOwnerPolicy;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Transaction execute(WithdrawAccountCommand command) {
        // Converted before opening the transaction: an invalid amount fails without locking the account.
        Money amount = Money.of(command.getAmount());
        checkAccountOwnerPolicy.validate(command.getAccountId(), command.getCustomerId());

        return unitOfWork.execute(() -> withdrawOnce(command.getAccountId(), amount, command.getIdempotencyKey()));
    }

    /**
     * The key is looked up only after the account is locked: a simultaneous request with the same key
     * waits here and then finds the transaction the first one recorded.
     */
    private Transaction withdrawOnce(UUID accountId, Money amount, UUID idempotencyKey) {
        Account account = accountRepository.findByIdWithLock(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));

        Optional<Transaction> existing =
                transactionRepository.findByAccountIdAndIdempotencyKey(accountId, idempotencyKey);
        if (existing.isPresent()) {
            existing.get().requireSameMovement(TransactionType.WITHDRAWAL, amount);
            return existing.get();
        }
        return withdraw(account, amount, idempotencyKey);
    }

    private Transaction withdraw(Account account, Money amount, UUID idempotencyKey) {
        account.withdraw(amount);
        accountRepository.save(account);

        Transaction transaction = transactionFactory.createWithdrawal(account, amount, idempotencyKey);
        return transactionRepository.save(transaction);
    }
}
