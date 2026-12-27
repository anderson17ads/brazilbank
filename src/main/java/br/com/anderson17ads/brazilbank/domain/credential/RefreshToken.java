package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Lets the client get a new access token without the password. Access tokens are short and cannot be cancelled;
 * refresh tokens are kept here, so they can.
 * <p>
 * Each one is used once: using it gives the next one of the same session (rotation). The tokens of one login are a
 * session (the family), which ends at the same moment for all of them, counted from the login. A token used a second
 * time means that two clients have it, one of them a thief: the whole session is revoked (see the use case).
 * <p>
 * Holds only the hash of the secret the client keeps, never the secret.
 */
public class RefreshToken {
    /**
     * The longest device description kept, in characters: enough for any real User-Agent to be recognized.
     */
    public static final int MAX_DEVICE_LENGTH = 200;

    private final UUID id;
    private final UUID customerId;
    private final UUID familyId;
    private final String tokenHash;
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime revokedAt;
    private final String device;

    /**
     * Rebuilds a token that was already recorded.
     */
    public RefreshToken(
            UUID id, UUID customerId, UUID familyId, String tokenHash, LocalDateTime createdAt, LocalDateTime expiresAt,
            LocalDateTime usedAt, LocalDateTime revokedAt, String device
    ) {
        this.id = id;
        this.customerId = customerId;
        this.familyId = familyId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.revokedAt = revokedAt;
        this.device = device;
    }

    /**
     * The first token of a new session (a login), which lasts {@code sessionDuration}.
     *
     * @param device how the device introduced itself (its User-Agent), or null: shown to the customer in the list of
     *               their sessions, so they can tell them apart. It is written by the client, so it is kept only as
     *               text to show, without control characters, and cut to {@link #MAX_DEVICE_LENGTH}
     */
    public static RefreshToken startSession(
            UUID customerId, String tokenHash, LocalDateTime now, Duration sessionDuration, String device
    ) {
        Objects.requireNonNull(customerId, "Customer id is required");
        Objects.requireNonNull(tokenHash, "Token hash is required");
        return new RefreshToken(UUID.randomUUID(), customerId, UUID.randomUUID(), tokenHash, now,
                now.plus(sessionDuration), null, null, describe(device));
    }

    /**
     * Counted in code points, as the database counts characters: a cut never splits a character (an emoji, say) in
     * two.
     */
    private static String describe(String device) {
        if (device == null) {
            return null;
        }
        String printable = device.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .limit(MAX_DEVICE_LENGTH)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString()
                .strip();
        return printable.isEmpty() ? null : printable;
    }

    /**
     * Uses this token and gives the next one of the session. The session does not get longer: a stolen token kept
     * alive by rotation still dies when the session ends.
     */
    public RefreshToken rotate(String nextTokenHash, LocalDateTime now) {
        Objects.requireNonNull(nextTokenHash, "Token hash is required");
        if (!isUsableAt(now)) {
            throw new IllegalStateException("Only a usable refresh token can be rotated");
        }
        this.usedAt = now;
        return new RefreshToken(UUID.randomUUID(), customerId, familyId, nextTokenHash, now, expiresAt, null, null,
                device);
    }

    public boolean isUsableAt(LocalDateTime now) {
        return !isUsed() && !isRevoked() && now.isBefore(expiresAt);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getUsedAt() {
        return usedAt;
    }

    public LocalDateTime getRevokedAt() {
        return revokedAt;
    }

    public String getDevice() {
        return device;
    }
}
