package br.com.anderson17ads.brazilbank.adapters.outbound.messages;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The event as other systems read it. Kept apart from the domain event so that renaming a domain field
 * does not break who consumes the message.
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
    @JsonProperty("occurred_at")
    private LocalDateTime occurredAt;
}
