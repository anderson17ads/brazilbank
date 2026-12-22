package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

/**
 * The refresh token, in the body: in the URL it would be written in access logs and browser histories.
 */
public record RefreshTokenRequest(
        @JsonProperty("refresh_token")
        @NotBlank(message = "Refresh token cannot be null")
        @Schema(description = "The refresh_token of the last login or refresh", example = "hX3k9...")
        String refreshToken
) {
    /**
     * Without this, the record would print every component, including refreshToken, wherever the object is logged.
     */
    @Override
    public String toString() {
        return "RefreshTokenRequest[refreshToken=***]";
    }
}
