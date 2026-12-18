package br.com.anderson17ads.brazilbank.adapters.inbound.dto.transaction;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class TransactionResponse {
    private UUID id;

    @JsonProperty("account_id")
    private UUID accountId;

    private TransactionType type;
    private BigDecimal amount;

    @JsonProperty("balance_after")
    private BigDecimal balanceAfter;

    @JsonProperty("created_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime createdAt;

    @JsonProperty("transfer_id")
    private UUID transferId;

    /**
     * Only in YIELD transactions: the day the yield refers to.
     */
    @JsonProperty("yield_date")
    private LocalDate yieldDate;
}
