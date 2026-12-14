package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public interface ListNotificationUseCase {
    PageResult<Notification> execute(ListNotificationCommand command);
}
