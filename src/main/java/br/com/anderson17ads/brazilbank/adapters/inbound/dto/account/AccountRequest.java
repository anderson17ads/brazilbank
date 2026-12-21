package br.com.anderson17ads.brazilbank.adapters.inbound.dto.account;

import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class AccountRequest {
    @NotNull(message = "Balance cannot be null")
    @Schema(description = "Initial balance: zero or more, at most 2 decimal places", example = "500.00")
    private BigDecimal balance;

    @NotNull(message = "Type cannot be null")
    private AccountType type;
}
