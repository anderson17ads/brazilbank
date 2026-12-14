package br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer;

import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;

public interface NotifyTransferUseCase {
    void execute(NotifyTransferCommand command);
}
