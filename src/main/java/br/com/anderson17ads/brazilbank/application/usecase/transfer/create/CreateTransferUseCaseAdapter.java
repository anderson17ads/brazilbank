package br.com.anderson17ads.brazilbank.application.usecase.transfer.create;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;

import java.util.Optional;
import java.util.UUID;

public class CreateTransferUseCaseAdapter implements CreateTransferUseCase {
    private final AccountRepository accountRepository;
    private final CheckAccountOwnerPolicy checkAccountOwnerPolicy;
    private final TransferRepository transferRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final TransferEventOutbox transferEventOutbox;
    private final UnitOfWork unitOfWork;

    public CreateTransferUseCaseAdapter(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransferRepository transferRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            TransferEventOutbox transferEventOutbox,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.checkAccountOwnerPolicy = checkAccountOwnerPolicy;
        this.transferRepository = transferRepository;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.transferEventOutbox = transferEventOutbox;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Transfer execute(CreateTransferCommand command) {
        Transfer transfer = new Transfer(
                command.getSourceAccountId(),
                command.getTargetAccountId(),
                Money.of(command.getAmount()),
                command.getIdempotencyKey()
        );

        // Only the source must belong to the customer: money can be sent to anyone.
        checkAccountOwnerPolicy.validate(transfer.getSourceAccountId(), command.getCustomerId());

        return unitOfWork.execute(() -> transferOnce(transfer));
    }

    /**
     * The key is looked up only after the accounts are locked: a simultaneous request with the same key
     * has the same source account, so it waits here and then finds the transfer the first one recorded.
     */
    private Transfer transferOnce(Transfer transfer) {
        LockedAccounts accounts = lockInConsistentOrder(transfer.getSourceAccountId(), transfer.getTargetAccountId());

        Optional<Transfer> existing = transferRepository.findBySourceAccountIdAndIdempotencyKey(
                transfer.getSourceAccountId(),
                transfer.getIdempotencyKey()
        );
        if (existing.isPresent()) {
            return requireSameMovement(existing.get(), transfer);
        }
        return moveMoney(transfer, accounts);
    }

    private static Transfer requireSameMovement(Transfer existing, Transfer requested) {
        if (!existing.isSameMovementAs(requested)) {
            throw new IdempotencyKeyReusedException(requested.getIdempotencyKey());
        }
        return existing;
    }

    private Transfer moveMoney(Transfer transfer, LockedAccounts accounts) {
        accounts.source.withdraw(transfer.getAmount());
        accounts.target.deposit(transfer.getAmount());
        accountRepository.save(accounts.source);
        accountRepository.save(accounts.target);

        Transfer saved = transferRepository.save(transfer);
        transactionRepository.save(transactionFactory.createTransferOut(accounts.source, saved));
        transactionRepository.save(transactionFactory.createTransferIn(accounts.target, saved));
        transferEventOutbox.add(TransferCompletedEvent.of(saved));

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
