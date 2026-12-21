package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transaction;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * @param yieldDate Only in YIELD transactions: the day the yield refers to.
 */
public record TransactionResponse(
        UUID id,

        @JsonProperty("account_id")
        UUID accountId,
        TransactionType type,
        BigDecimal amount,

        @JsonProperty("balance_after")
        BigDecimal balanceAfter,

        @JsonProperty("created_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime createdAt,

        @JsonProperty("transfer_id")
        UUID transferId,

        @JsonProperty("yield_date")
        LocalDate yieldDate
) {
}
