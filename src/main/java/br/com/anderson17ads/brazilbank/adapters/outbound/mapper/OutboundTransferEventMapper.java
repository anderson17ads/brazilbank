package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.messages.TransferCompletedMessage;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;

public class OutboundTransferEventMapper {
    public static TransferCompletedMessage toMessage(TransferCompletedEvent event) {
        TransferCompletedMessage message = new TransferCompletedMessage();
        message.setTransferId(event.getTransferId());
        message.setSourceAccountId(event.getSourceAccountId());
        message.setTargetAccountId(event.getTargetAccountId());
        message.setAmount(event.getAmount().getAmount());
        message.setOccurredAt(event.getOccurredAt());
        return message;
    }
}
