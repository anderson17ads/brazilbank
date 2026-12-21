package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferResponse;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.command.transfer.FindByIdTransferCommand;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

import java.util.UUID;

public class InboundTransferMapper {
    public static CreateTransferCommand toCommand(UUID customerId, TransferRequest request, UUID idempotencyKey) {
        return new CreateTransferCommand(
                customerId,
                request.sourceAccountId(),
                request.targetAccountId(),
                request.amount(),
                idempotencyKey
        );
    }

    public static FindByIdTransferCommand toFindByIdCommand(UUID customerId, UUID transferId) {
        return new FindByIdTransferCommand(customerId, transferId);
    }

    public static TransferResponse toResponse(Transfer transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getTargetAccountId(),
                transfer.getAmount().getAmount(),
                transfer.getCreatedAt()
        );
    }
}
