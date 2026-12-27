package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A session that still works, as its customer sees it in the list of their sessions.
 *
 * @param id         the session (the family of its refresh tokens), also in the access tokens ({@code sid})
 * @param startedAt  the login
 * @param lastUsedAt the last time it got tokens: the login, or the last renewal
 * @param expiresAt  when it ends by itself, 7 days after the login
 * @param device     how the device introduced itself at the login (its User-Agent), or null if unknown
 */
public record ActiveSession(
        UUID id,
        LocalDateTime startedAt,
        LocalDateTime lastUsedAt,
        LocalDateTime expiresAt,
        String device
) {
}
