package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Email cannot be null")
        @Schema(example = "joao.pereira@example.com")
        String email,

        @NotBlank(message = "Password cannot be null")
        @Schema(example = "my-password-123")
        String password
) {
    /**
     * Without this, the record would print every component, including email and password, wherever the object is
     * logged.
     */
    @Override
    public String toString() {
        return "LoginRequest[email=***, password=***]";
    }
}
