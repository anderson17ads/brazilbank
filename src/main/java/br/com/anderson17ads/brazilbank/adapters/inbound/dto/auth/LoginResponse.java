package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @JsonProperty("access_token")
        String accessToken,

        @JsonProperty("token_type")
        @Schema(example = "Bearer")
        String tokenType,

        @JsonProperty("expires_in")
        @Schema(description = "Seconds until the access token expires", example = "900")
        long expiresIn,

        @JsonProperty("refresh_token")
        @Schema(description = "Gets the next access token (POST /auth/refresh) without the password. Works once: "
                + "keep the new one each refresh gives")
        String refreshToken
) {
    /**
     * Without this, the record would print every component, including the tokens, wherever the object is logged.
     */
    @Override
    public String toString() {
        return "LoginResponse[accessToken=***, tokenType=" + tokenType + ", expiresIn=" + expiresIn
                + ", refreshToken=***]";
    }
}
