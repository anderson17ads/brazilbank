package br.com.anderson17ads.brazilbank.application.usecase.transfer.findById;

import br.com.anderson17ads.brazilbank.application.command.transfer.FindByIdTransferCommand;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;
import br.com.anderson17ads.brazilbank.domain.transfer.policy.CheckTransferParticipantPolicy;

public class FindByIdTransferUseCaseAdapter implements FindByIdTransferUseCase {
    private final TransferRepository transferRepository;
    private final CheckTransferParticipantPolicy checkTransferParticipantPolicy;

    public FindByIdTransferUseCaseAdapter(
            TransferRepository transferRepository,
            CheckTransferParticipantPolicy checkTransferParticipantPolicy
    ) {
        this.transferRepository = transferRepository;
        this.checkTransferParticipantPolicy = checkTransferParticipantPolicy;
    }

    @Override
    public Transfer execute(FindByIdTransferCommand command) {
        Transfer transfer = transferRepository.findById(command.getTransferId())
                .orElseThrow(() -> new TransferNotFoundException(command.getTransferId()));
        checkTransferParticipantPolicy.validate(transfer, command.getCustomerId());

        return transfer;
    }
}
