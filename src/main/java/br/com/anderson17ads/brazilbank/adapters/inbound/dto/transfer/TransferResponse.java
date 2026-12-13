package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class TransferResponse {
    private UUID id;

    @JsonProperty("source_account_id")
    private UUID sourceAccountId;

    @JsonProperty("target_account_id")
    private UUID targetAccountId;

    private BigDecimal amount;

    @JsonProperty("created_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime createdAt;
}
