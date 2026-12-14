package br.com.anderson17ads.brazilbank.adapters.inbound.messages;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What the notification consumer needs from the event. It has its own class, with only the fields it uses,
 * as if it lived in another system: new fields in the event do not affect it.
 */
@Data
public class TransferCompletedMessage {
    @JsonProperty("transfer_id")
    private UUID transferId;
    @JsonProperty("source_account_id")
    private UUID sourceAccountId;
    @JsonProperty("target_account_id")
    private UUID targetAccountId;
    private BigDecimal amount;
}
