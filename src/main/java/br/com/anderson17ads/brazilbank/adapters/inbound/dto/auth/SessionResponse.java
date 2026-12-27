package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

public record SessionResponse(
        @Schema(description = "The session, to end it with DELETE /auth/sessions/{id}")
        UUID id,

        @Schema(description = "How the device introduced itself at the login (its User-Agent, up to 200 characters). "
                + "Null for a device that did not say, or a session started before this was kept",
                example = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X)")
        String device,

        @JsonProperty("started_at")
        @Schema(description = "The login")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime startedAt,

        @JsonProperty("last_used_at")
        @Schema(description = "The last time the session got tokens: the login, or the last renewal (every 15 minutes "
                + "while the device is in use)")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime lastUsedAt,

        @JsonProperty("expires_at")
        @Schema(description = "When the session ends by itself, 7 days after the login")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime expiresAt,

        @Schema(description = "Whether it is the session of the access token of this request")
        boolean current
) {
}
