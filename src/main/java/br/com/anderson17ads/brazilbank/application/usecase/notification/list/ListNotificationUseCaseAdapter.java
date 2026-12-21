package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAccessPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;

public class ListNotificationUseCaseAdapter implements ListNotificationUseCase {
    private final CheckCustomerAccessPolicy checkCustomerAccessPolicy;
    private final NotificationRepository notificationRepository;

    public ListNotificationUseCaseAdapter(
            CheckCustomerAccessPolicy checkCustomerAccessPolicy,
            NotificationRepository notificationRepository
    ) {
        this.checkCustomerAccessPolicy = checkCustomerAccessPolicy;
        this.notificationRepository = notificationRepository;
    }

    /**
     * A cursor only says where to start reading. The customer always comes from the command, after the access check,
     * never from the cursor.
     */
    @Override
    public CursorPage<Notification> execute(ListNotificationCommand command) {
        // Without this check, any other customer would look like a customer with no notifications.
        checkCustomerAccessPolicy.validate(command.getCustomerId(), command.getRequesterId());

        return command.getAfter()
                .map(after -> notificationRepository.findByCustomerIdAfter(command.getCustomerId(), after, command.getSize()))
                .orElseGet(() -> notificationRepository.findByCustomerId(command.getCustomerId(), command.getSize()));
    }
}
