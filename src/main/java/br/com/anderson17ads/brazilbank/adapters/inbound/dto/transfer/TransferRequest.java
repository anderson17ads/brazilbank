package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class TransferRequest {
    @NotNull(message = "Source account id cannot be null")
    @JsonProperty("source_account_id")
    private UUID sourceAccountId;

    @NotNull(message = "Target account id cannot be null")
    @JsonProperty("target_account_id")
    private UUID targetAccountId;

    @NotNull(message = "Amount cannot be null")
    @Schema(description = "Greater than zero, at most 2 decimal places", example = "25.00")
    private BigDecimal amount;
}
