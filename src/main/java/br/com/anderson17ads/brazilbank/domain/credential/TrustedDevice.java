package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A device (an app, a browser) where the customer already logged in with the right password. It keeps a device token
 * and sends it with the next logins.
 * <p>
 * Logins from it have a count of failures of their own: the lock of the e-mail ({@link LoginAttempts}), which anyone
 * who knows the e-mail can trigger with 5 wrong passwords, does not keep the customer out of it. Only the logins
 * without a trusted device share the lock of the e-mail, so guessing from many places is still limited (the device
 * cookies of the OWASP).
 * <p>
 * It is remembered for a while after the last login from it. Holds only the hash of the token, never the token.
 */
public class TrustedDevice {
    private final UUID id;
    private final UUID customerId;
    private final String tokenHash;
    private final LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LoginFailures failures;

    /**
     * Rebuilds a device that was already recorded.
     */
    public TrustedDevice(
            UUID id, UUID customerId, String tokenHash, LocalDateTime createdAt, LocalDateTime expiresAt,
            LoginFailures failures
    ) {
        this.id = id;
        this.customerId = customerId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.failures = failures;
    }

    /**
     * The device of a login that just succeeded, remembered for {@code rememberFor}.
     */
    public static TrustedDevice trust(UUID customerId, String tokenHash, LocalDateTime now, Duration rememberFor) {
        Objects.requireNonNull(customerId, "Customer id is required");
        Objects.requireNonNull(tokenHash, "Token hash is required");
        return new TrustedDevice(UUID.randomUUID(), customerId, tokenHash, now, now.plus(rememberFor),
                LoginFailures.none());
    }

    /**
     * Whether a login with this device for the customer counts on the device, and not on the e-mail. A device of
     * another customer, or forgotten, does not: the login falls back to the lock of the e-mail.
     */
    public boolean isTrustedFor(UUID customerId, LocalDateTime now) {
        return this.customerId.equals(customerId) && now.isBefore(expiresAt);
    }

    public boolean isLockedAt(LocalDateTime now) {
        return failures.isLockedAt(now);
    }

    public Duration remainingLockAt(LocalDateTime now) {
        return failures.remainingLockAt(now);
    }

    public void registerFailureAt(LocalDateTime now) {
        failures.registerFailureAt(now);
    }

    /**
     * The right password from this device: its failures are forgotten, and it is remembered for longer.
     */
    public void loggedInAt(LocalDateTime now, Duration rememberFor) {
        failures = LoginFailures.none();
        expiresAt = now.plus(rememberFor);
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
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

    public LoginFailures getFailures() {
        return failures;
    }
}
