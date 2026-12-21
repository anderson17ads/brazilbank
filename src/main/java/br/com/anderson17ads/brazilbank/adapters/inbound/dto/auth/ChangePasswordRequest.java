package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @JsonProperty("current_password")
        @NotBlank(message = "Current password cannot be null")
        @Schema(example = "my-password-123")
        String currentPassword,

        @JsonProperty("new_password")
        @NotBlank(message = "New password cannot be null")
        @Schema(description = "At least 8 characters and at most 72 bytes", example = "my-new-password-456")
        String newPassword
) {
    /**
     * Without this, the record would print every component, including currentPassword and newPassword, wherever the
     * object is logged.
     */
    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=***, newPassword=***]";
    }
}
