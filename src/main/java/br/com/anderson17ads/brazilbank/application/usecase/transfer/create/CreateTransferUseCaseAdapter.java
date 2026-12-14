package br.com.anderson17ads.brazilbank.application.usecase.transfer.create;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;

import java.util.UUID;

public class CreateTransferUseCaseAdapter implements CreateTransferUseCase {
    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final UnitOfWork unitOfWork;

    public CreateTransferUseCaseAdapter(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Transfer execute(CreateTransferCommand command) {
        Transfer transfer = new Transfer(
                command.getSourceAccountId(),
                command.getTargetAccountId(),
                Money.of(command.getAmount())
        );

        return unitOfWork.execute(() -> transfer(transfer));
    }

    private Transfer transfer(Transfer transfer) {
        LockedAccounts accounts = lockInConsistentOrder(transfer.getSourceAccountId(), transfer.getTargetAccountId());

        accounts.source.withdraw(transfer.getAmount());
        accounts.target.deposit(transfer.getAmount());
        accountRepository.save(accounts.source);
        accountRepository.save(accounts.target);

        Transfer saved = transferRepository.save(transfer);
        transactionRepository.save(transactionFactory.createTransferOut(accounts.source, saved));
        transactionRepository.save(transactionFactory.createTransferIn(accounts.target, saved));

        return saved;
    }

    /**
     * Two transfers in opposite directions (A -> B and B -> A) that lock "source first" would each
     * hold one account and wait forever for the other (deadlock). Locking always in the same order,
     * whatever the direction, makes the second one simply wait for the first.
     */
    private LockedAccounts lockInConsistentOrder(UUID sourceId, UUID targetId) {
        if (sourceId.compareTo(targetId) < 0) {
            Account source = lock(sourceId);
            Account target = lock(targetId);
            return new LockedAccounts(source, target);
        }

        Account target = lock(targetId);
        Account source = lock(sourceId);
        return new LockedAccounts(source, target);
    }

    private Account lock(UUID accountId) {
        return accountRepository.findByIdWithLock(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    private static final class LockedAccounts {
        private final Account source;
        private final Account target;

        private LockedAccounts(Account source, Account target) {
            this.source = source;
            this.target = target;
        }
    }
}
