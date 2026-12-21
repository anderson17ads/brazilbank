package br.com.anderson17ads.brazilbank.adapters.outbound.messages;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The event as other systems read it. Kept apart from the domain event so that renaming a domain field
 * does not break who consumes the message.
 */
public record TransferCompletedMessage(
        @JsonProperty("transfer_id")
        UUID transferId,

        @JsonProperty("source_account_id")
        UUID sourceAccountId,

        @JsonProperty("target_account_id")
        UUID targetAccountId,
        BigDecimal amount,

        @JsonProperty("occurred_at")
        LocalDateTime occurredAt
) {
}
