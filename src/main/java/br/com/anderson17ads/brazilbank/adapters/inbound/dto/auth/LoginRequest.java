package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Email cannot be null")
        @Schema(example = "joao.pereira@example.com")
        String email,

        @NotBlank(message = "Password cannot be null")
        @Schema(example = "my-password-123")
        String password,

        @JsonProperty("device_token")
        @Size(max = DEVICE_TOKEN_MAX_LENGTH, message = "Device token is too long")
        @Schema(description = "Optional: the device_token a previous login gave this device. With it, the login counts "
                + "its failures on this device, and a lock of the e-mail does not keep the customer out")
        String deviceToken
) {
    // A device token has 43 characters (256 bits in Base64); a much longer one is not a token and is not even hashed
    static final int DEVICE_TOKEN_MAX_LENGTH = 100;

    /**
     * Without this, the record would print every component, including email, password and deviceToken, wherever the
     * object is logged.
     */
    @Override
    public String toString() {
        return "LoginRequest[email=***, password=***, deviceToken=***]";
    }
}
