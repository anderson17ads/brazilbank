package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

import jakarta.validation.constraints.NotBlank;

@Data
public class ChangePasswordRequest {
    @JsonProperty("current_password")
    @NotBlank(message = "Current password cannot be null")
    @Schema(example = "my-password-123")
    @ToString.Exclude
    private String currentPassword;

    @JsonProperty("new_password")
    @NotBlank(message = "New password cannot be null")
    @Schema(description = "At least 8 characters and at most 72 bytes", example = "my-new-password-456")
    @ToString.Exclude
    private String newPassword;
}
