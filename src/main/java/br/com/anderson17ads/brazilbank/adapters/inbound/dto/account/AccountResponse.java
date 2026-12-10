package br.com.anderson17ads.brazilbank.adapters.inbound.dto.account;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class AccountResponse {
    private UUID id;
    private String number;
    private BigDecimal balance;

    @JsonProperty("customer_id")
    private UUID customerId;
    private AccountType type;

    @JsonProperty("created_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime createdAt;

    @JsonProperty("updated_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime updatedAt;

    @JsonProperty("deleted_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime deletedAt;
}
