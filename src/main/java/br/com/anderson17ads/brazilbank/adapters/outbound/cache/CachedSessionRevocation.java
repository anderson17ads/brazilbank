package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.UUID;

/**
 * Whether a session was ended, as it is stored in the cache. It carries the session and its own end of life, both
 * encrypted with it: whoever writes to Redis cannot put the answer of another session in this one's key, nor put back
 * an old "active" after a logout (see {@link CachingRefreshTokenRepository}).
 */
public record CachedSessionRevocation(
        @JsonProperty("session_id")
        UUID sessionId,

        boolean revoked,

        @JsonProperty("valid_until")
        Instant validUntil
) {
    public boolean answersFor(UUID sessionId, Instant now) {
        return this.sessionId.equals(sessionId) && now.isBefore(validUntil);
    }
}
