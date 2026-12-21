package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record TransferRequest(
        @NotNull(message = "Source account id cannot be null")
        @JsonProperty("source_account_id")
        UUID sourceAccountId,

        @NotNull(message = "Target account id cannot be null")
        @JsonProperty("target_account_id")
        UUID targetAccountId,

        @NotNull(message = "Amount cannot be null")
        @Schema(description = "Greater than zero, at most 2 decimal places", example = "25.00")
        BigDecimal amount
) {
}
