package br.com.anderson17ads.brazilbank.application.usecase.transfer.findById;

import br.com.anderson17ads.brazilbank.application.command.transfer.FindByIdTransferCommand;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

public interface FindByIdTransferUseCase {
    Transfer execute(FindByIdTransferCommand command);
}
