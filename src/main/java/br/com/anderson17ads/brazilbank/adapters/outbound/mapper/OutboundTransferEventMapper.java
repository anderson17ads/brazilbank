package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;

public class OutboundTransferEventMapper {
    public static TransferCompletedMessage toMessage(TransferCompletedEvent event) {
        return new TransferCompletedMessage(
                event.getTransferId(),
                event.getSourceAccountId(),
                event.getTargetAccountId(),
                event.getAmount().getAmount(),
                event.getOccurredAt()
        );
    }
}
