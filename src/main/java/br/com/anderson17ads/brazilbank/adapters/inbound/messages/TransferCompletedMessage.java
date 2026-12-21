package br.com.anderson17ads.brazilbank.adapters.inbound.messages;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What the notification consumer needs from the event. It has its own class, with only the fields it uses,
 * as if it lived in another system: new fields in the event do not affect it.
 */
public record TransferCompletedMessage(
        @JsonProperty("transfer_id")
        UUID transferId,

        @JsonProperty("source_account_id")
        UUID sourceAccountId,

        @JsonProperty("target_account_id")
        UUID targetAccountId,
        BigDecimal amount
) {
}
