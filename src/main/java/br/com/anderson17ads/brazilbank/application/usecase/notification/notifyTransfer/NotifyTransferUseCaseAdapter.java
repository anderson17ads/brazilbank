package br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer;

import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationFactory;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.util.UUID;

/**
 * Notifies both sides of a transfer.
 */
public class NotifyTransferUseCaseAdapter implements NotifyTransferUseCase {
    private final AccountRepository accountRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationFactory notificationFactory;
    private final UnitOfWork unitOfWork;

    public NotifyTransferUseCaseAdapter(
            AccountRepository accountRepository,
            NotificationRepository notificationRepository,
            NotificationFactory notificationFactory,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.notificationRepository = notificationRepository;
        this.notificationFactory = notificationFactory;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void execute(NotifyTransferCommand command) {
        Money amount = Money.of(command.getAmount());

        unitOfWork.execute(() -> {
            notifyOnce(command, amount);
            return null;
        });
    }

    /**
     * The same message may be delivered more than once: the repetition finds the notifications and does nothing.
     * If two deliveries run at the same moment, the UNIQUE constraint refuses the second, which is then retried.
     */
    private void notifyOnce(NotifyTransferCommand command, Money amount) {
        UUID transferId = command.getTransferId();
        if (notificationRepository.existsByTransferId(transferId)) {
            return;
        }

        Account source = findAccount(command.getSourceAccountId());
        Account target = findAccount(command.getTargetAccountId());
        notificationRepository.save(notificationFactory.createTransferSent(transferId, source, target, amount));
        notificationRepository.save(notificationFactory.createTransferReceived(transferId, source, target, amount));
    }

    private Account findAccount(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }
}
