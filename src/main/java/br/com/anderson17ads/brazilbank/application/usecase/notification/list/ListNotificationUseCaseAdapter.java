package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAccessPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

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

    @Override
    public PageResult<Notification> execute(ListNotificationCommand command) {
        // Without this check, any other customer would look like a customer with no notifications.
        checkCustomerAccessPolicy.validate(command.getCustomerId(), command.getRequesterId());

        return notificationRepository.findByCustomerId(command.getCustomerId(), command.getPage(), command.getSize());
    }
}
