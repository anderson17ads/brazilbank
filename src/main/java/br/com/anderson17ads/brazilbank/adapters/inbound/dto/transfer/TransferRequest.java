package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;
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
    private BigDecimal amount;
}
