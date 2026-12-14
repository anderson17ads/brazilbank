package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Data
public class LoginResponse {
    @JsonProperty("access_token")
    @ToString.Exclude
    private String accessToken;

    @JsonProperty("token_type")
    @Schema(example = "Bearer")
    private String tokenType;

    @JsonProperty("expires_in")
    @Schema(description = "Seconds until the token expires", example = "3600")
    private long expiresIn;
}
