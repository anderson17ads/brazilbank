package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferResponse;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

import java.util.UUID;

public class InboundTransferMapper {
    public static CreateTransferCommand toCommand(TransferRequest request, UUID idempotencyKey) {
        return new CreateTransferCommand(
                request.getSourceAccountId(),
                request.getTargetAccountId(),
                request.getAmount(),
                idempotencyKey
        );
    }

    public static TransferResponse toResponse(Transfer transfer) {
        TransferResponse response = new TransferResponse();
        response.setId(transfer.getId());
        response.setSourceAccountId(transfer.getSourceAccountId());
        response.setTargetAccountId(transfer.getTargetAccountId());
        response.setAmount(transfer.getAmount().getAmount());
        response.setCreatedAt(transfer.getCreatedAt());
        return response;
    }
}
