package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequest(
        @JsonProperty("email")
        @NotBlank(message = "Email cannot be null")
        @Schema(example = "joao.pereira@example.com")
        String email
) {
    @Override
    public String toString() {
        return "PasswordResetRequest[email=***]";
    }
}
