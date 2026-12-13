package br.com.anderson17ads.brazilbank.adapters.inbound.dto.account;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class WithdrawalRequest {
    @NotNull(message = "Amount cannot be null")
    private BigDecimal amount;
}
