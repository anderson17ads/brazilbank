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
 * <p>
 * The request is recorded without a code: the code is made when the e-mail is sent ({@link #startDeliveryAt}), so no
 * code waits in the database for a delivery, and a delivery that fails is tried again with a new code, until
 * {@link #DELIVERY_DEADLINE}.
 */
public class PasswordReset {
    /**
     * How long a code works, from the moment it is made and sent.
     */
    public static final Duration VALIDITY = Duration.ofMinutes(15);
    public static final int MAX_FAILED_ATTEMPTS = 5;
    /**
     * Each request sends an e-mail: without a pause, anyone could flood a customer's inbox, or ask for codes faster
     * to guess more of them.
     */
    public static final Duration MIN_INTERVAL_BETWEEN_REQUESTS = Duration.ofMinutes(1);
    /**
     * How long a delivery that has started (or failed) waits before being tried again. Longer than the time the mail
     * server may take to answer: two tries of the same request never run at once.
     */
    public static final Duration DELIVERY_RETRY_INTERVAL = Duration.ofSeconds(30);
    /**
     * Past this, an e-mail not sent yet is given up: the customer, who asked for it a while ago, asks again.
     */
    public static final Duration DELIVERY_DEADLINE = Duration.ofMinutes(15);

    private final UUID customerId;
    private final LocalDateTime createdAt;
    private String codeHash;
    private LocalDateTime expiresAt;
    private int failedAttempts;
    private LocalDateTime usedAt;
    private int deliveryAttempts;
    private LocalDateTime nextDeliveryAt;
    private LocalDateTime deliveredAt;

    /**
     * Rebuilds a request that was already recorded.
     */
    public PasswordReset(
            UUID customerId, String codeHash, LocalDateTime createdAt, LocalDateTime expiresAt, int failedAttempts,
            LocalDateTime usedAt, int deliveryAttempts, LocalDateTime nextDeliveryAt, LocalDateTime deliveredAt
    ) {
        this.customerId = customerId;
        this.codeHash = codeHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.failedAttempts = failedAttempts;
        this.usedAt = usedAt;
        this.deliveryAttempts = deliveryAttempts;
        this.nextDeliveryAt = nextDeliveryAt;
        this.deliveredAt = deliveredAt;
    }

    /**
     * A new request, with no code yet: its e-mail is due now.
     */
    public static PasswordReset request(UUID customerId, LocalDateTime now) {
        Objects.requireNonNull(customerId, "Customer id is required");
        return new PasswordReset(customerId, null, now, now.plus(VALIDITY), 0, null, 0, now, null);
    }

    /**
     * Whether a new request may replace this one now.
     */
    public boolean canBeReplacedAt(LocalDateTime now) {
        return !now.isBefore(createdAt.plus(MIN_INTERVAL_BETWEEN_REQUESTS));
    }

    /**
     * Whether this is still the request made at that moment, and not a newer one that replaced it.
     */
    public boolean wasRequestedAt(LocalDateTime requestedAt) {
        return createdAt.equals(requestedAt);
    }

    /**
     * Whether its e-mail should be sent now: not sent yet, not being tried right now, and not given up.
     */
    public boolean isDueForDeliveryAt(LocalDateTime now) {
        return deliveredAt == null && usedAt == null && !now.isBefore(nextDeliveryAt)
                && now.isBefore(createdAt.plus(DELIVERY_DEADLINE));
    }

    /**
     * A new code, about to be sent: it replaces the code of a try that failed (which nobody received) and works for
     * {@link #VALIDITY} from now. The next try waits {@link #DELIVERY_RETRY_INTERVAL}, also when this one never ends
     * (the application stopped while sending).
     */
    public void startDeliveryAt(String newCodeHash, LocalDateTime now) {
        Objects.requireNonNull(newCodeHash, "Code hash is required");
        if (!isDueForDeliveryAt(now)) {
            throw new IllegalStateException("Only a password reset whose e-mail is due can be sent");
        }
        this.codeHash = newCodeHash;
        this.expiresAt = now.plus(VALIDITY);
        this.deliveryAttempts++;
        this.nextDeliveryAt = now.plus(DELIVERY_RETRY_INTERVAL);
    }

    /**
     * The mail server accepted the e-mail: it is not sent again.
     */
    public void markDeliveredAt(LocalDateTime now) {
        if (codeHash == null) {
            throw new IllegalStateException("Only a password reset with a code can be delivered");
        }
        this.deliveredAt = now;
    }

    /**
     * A code can only be typed once it was sent: a request with no code yet accepts none.
     */
    public boolean isUsableAt(LocalDateTime now) {
        return codeHash != null && usedAt == null && failedAttempts < MAX_FAILED_ATTEMPTS && now.isBefore(expiresAt);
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

    public int getDeliveryAttempts() {
        return deliveryAttempts;
    }

    public LocalDateTime getNextDeliveryAt() {
        return nextDeliveryAt;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }
}
