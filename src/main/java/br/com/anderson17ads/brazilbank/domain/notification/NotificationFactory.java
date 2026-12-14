package br.com.anderson17ads.brazilbank.domain.notification;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

import java.util.UUID;

/**
 * Knows who is told and what is said about each event.
 */
public class NotificationFactory {
    public Notification createTransferSent(UUID transferId, Account source, Account target, Money amount) {
        return new Notification(
                source.getCustomerId(),
                transferId,
                NotificationType.TRANSFER_SENT,
                String.format("You sent R$ %s to account %s", amount, target.getNumber().getValue())
        );
    }

    public Notification createTransferReceived(UUID transferId, Account source, Account target, Money amount) {
        return new Notification(
                target.getCustomerId(),
                transferId,
                NotificationType.TRANSFER_RECEIVED,
                String.format("You received R$ %s from account %s", amount, source.getNumber().getValue())
        );
    }
}
