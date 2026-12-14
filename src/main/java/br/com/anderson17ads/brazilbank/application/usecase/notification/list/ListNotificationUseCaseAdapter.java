package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public class ListNotificationUseCaseAdapter implements ListNotificationUseCase {
    private final CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy;
    private final NotificationRepository notificationRepository;

    public ListNotificationUseCaseAdapter(
            CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy,
            NotificationRepository notificationRepository
    ) {
        this.checkCustomerExistsByUuidPolicy = checkCustomerExistsByUuidPolicy;
        this.notificationRepository = notificationRepository;
    }

    @Override
    public PageResult<Notification> execute(ListNotificationCommand command) {
        // Without this check, an unknown customer would look like a customer with no notifications.
        checkCustomerExistsByUuidPolicy.validate(command.getCustomerId());

        return notificationRepository.findByCustomerId(command.getCustomerId(), command.getPage(), command.getSize());
    }
}
