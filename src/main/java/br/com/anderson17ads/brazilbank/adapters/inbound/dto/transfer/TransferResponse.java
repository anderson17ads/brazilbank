package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransferResponse(
        UUID id,

        @JsonProperty("source_account_id")
        UUID sourceAccountId,

        @JsonProperty("target_account_id")
        UUID targetAccountId,
        BigDecimal amount,

        @JsonProperty("created_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime createdAt
) {
}
