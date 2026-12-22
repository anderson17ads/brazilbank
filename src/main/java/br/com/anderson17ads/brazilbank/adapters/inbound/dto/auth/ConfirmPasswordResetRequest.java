package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record ConfirmPasswordResetRequest(
        @JsonProperty("email")
        @NotBlank(message = "Email cannot be null")
        @Schema(example = "joao.pereira@example.com")
        String email,

        @JsonProperty("code")
        @NotBlank(message = "Code cannot be null")
        @Schema(description = "The 8 digits sent by e-mail", example = "04817263")
        String code,

        @JsonProperty("new_password")
        @NotBlank(message = "New password cannot be null")
        @Schema(description = "At least 8 characters and at most 72 bytes", example = "my-new-password-456")
        String newPassword
) {
    @Override
    public String toString() {
        return "ConfirmPasswordResetRequest[email=***, code=***, newPassword=***]";
    }
}
