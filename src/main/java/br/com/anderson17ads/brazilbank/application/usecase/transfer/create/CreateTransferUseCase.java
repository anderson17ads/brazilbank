package br.com.anderson17ads.brazilbank.application.usecase.transfer.create;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

public interface CreateTransferUseCase {
    Transfer execute(CreateTransferCommand command);
}
