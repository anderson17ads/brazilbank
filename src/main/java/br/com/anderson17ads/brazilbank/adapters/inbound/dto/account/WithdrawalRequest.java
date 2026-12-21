package br.com.anderson17ads.brazilbank.adapters.inbound.dto.account;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record WithdrawalRequest(
        @NotNull(message = "Amount cannot be null")
        @Schema(description = "Greater than zero, at most 2 decimal places", example = "20.00")
        BigDecimal amount
) {
}
