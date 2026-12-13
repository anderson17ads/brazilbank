package br.com.anderson17ads.brazilbank.application.usecase.transfer.findById;

import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;

import java.util.UUID;

public class FindByIdTransferUseCaseAdapter implements FindByIdTransferUseCase {
    private final TransferRepository transferRepository;

    public FindByIdTransferUseCaseAdapter(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @Override
    public Transfer execute(UUID id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new TransferNotFoundException(id));
    }
}
