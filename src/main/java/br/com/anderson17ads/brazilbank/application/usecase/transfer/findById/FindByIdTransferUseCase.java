package br.com.anderson17ads.brazilbank.application.usecase.transfer.findById;

import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

import java.util.UUID;

public interface FindByIdTransferUseCase {
    Transfer execute(UUID id);
}
