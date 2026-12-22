package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A request to choose a new password without knowing the current one, proved by a code sent to the customer's
 * e-mail. One per customer: a new request replaces the previous code.
 * <p>
 * The code is short (people type it), so guessing is limited three ways: it expires soon, it accepts only a few
 * wrong tries, and a new one can be asked only once a minute. Holds only the hash of the code.
 */
public class PasswordReset {
    public static final Duration VALIDITY = Duration.ofMinutes(15);
    public static final int MAX_FAILED_ATTEMPTS = 5;
    /**
     * Each request sends an e-mail: without a pause, anyone could flood a customer's inbox, or ask for codes faster
     * to guess more of them.
     */
    public static final Duration MIN_INTERVAL_BETWEEN_REQUESTS = Duration.ofMinutes(1);

    private final UUID customerId;
    private final String codeHash;
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    private int failedAttempts;
    private LocalDateTime usedAt;

    /**
     * Rebuilds a request that was already recorded.
     */
    public PasswordReset(
            UUID customerId, String codeHash, LocalDateTime createdAt, LocalDateTime expiresAt, int failedAttempts,
            LocalDateTime usedAt
    ) {
        this.customerId = customerId;
        this.codeHash = codeHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.failedAttempts = failedAttempts;
        this.usedAt = usedAt;
    }

    /**
     * A new request, valid for {@link #VALIDITY}.
     */
    public static PasswordReset request(UUID customerId, String codeHash, LocalDateTime now) {
        Objects.requireNonNull(customerId, "Customer id is required");
        Objects.requireNonNull(codeHash, "Code hash is required");
        return new PasswordReset(customerId, codeHash, now, now.plus(VALIDITY), 0, null);
    }

    /**
     * Whether a new request may replace this one now.
     */
    public boolean canBeReplacedAt(LocalDateTime now) {
        return !now.isBefore(createdAt.plus(MIN_INTERVAL_BETWEEN_REQUESTS));
    }

    public boolean isUsableAt(LocalDateTime now) {
        return usedAt == null && failedAttempts < MAX_FAILED_ATTEMPTS && now.isBefore(expiresAt);
    }

    /**
     * A wrong code. After {@link #MAX_FAILED_ATTEMPTS}, not even the right one works: the customer asks for another.
     */
    public void registerFailure() {
        failedAttempts++;
    }

    /**
     * The code worked: it never works again.
     */
    public void markUsedAt(LocalDateTime now) {
        if (!isUsableAt(now)) {
            throw new IllegalStateException("Only a usable password reset can be used");
        }
        this.usedAt = now;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public LocalDateTime getUsedAt() {
        return usedAt;
    }
}
