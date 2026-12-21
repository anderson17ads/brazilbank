package br.com.anderson17ads.brazilbank.adapters.inbound.dto.account;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String number,
        BigDecimal balance,

        @JsonProperty("customer_id")
        UUID customerId,
        AccountType type,

        @JsonProperty("created_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime createdAt,

        @JsonProperty("updated_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime updatedAt,

        @JsonProperty("deleted_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime deletedAt
) {
}
