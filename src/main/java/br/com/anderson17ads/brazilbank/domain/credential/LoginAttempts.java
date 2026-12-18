package br.com.anderson17ads.brazilbank.domain.credential;

import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Failed logins of one e-mail, to stop someone from guessing passwords: after too many failures in a short time,
 * the e-mail is locked for a while. It works the same for e-mails that are not customers, so it reveals nothing.
 */
public class LoginAttempts {
    public static final int MAX_FAILURES = 5;
    public static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final Email email;
    private int failedCount;
    private LocalDateTime firstFailureAt;
    private LocalDateTime lockedUntil;

    /**
     * Rebuilds the attempts already recorded for the e-mail.
     */
    public LoginAttempts(Email email, int failedCount, LocalDateTime firstFailureAt, LocalDateTime lockedUntil) {
        this.email = Objects.requireNonNull(email, "Email is required");
        this.failedCount = failedCount;
        this.firstFailureAt = firstFailureAt;
        this.lockedUntil = lockedUntil;
    }

    /**
     * An e-mail without failures.
     */
    public static LoginAttempts none(Email email) {
        return new LoginAttempts(email, 0, null, null);
    }

    public boolean isLockedAt(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * Neither locked nor counting failures: the row holds nothing worth keeping, and an e-mail without a row
     * behaves exactly the same ({@link #none}). The cleanup job deletes these rows.
     */
    public boolean isInactiveAt(LocalDateTime now) {
        return !isLockedAt(now) && (firstFailureAt == null || !now.isBefore(firstFailureAt.plus(FAILURE_WINDOW)));
    }

    /**
     * How long until the lock ends. Zero when not locked.
     */
    public Duration remainingLockAt(LocalDateTime now) {
        return isLockedAt(now) ? Duration.between(now, lockedUntil) : Duration.ZERO;
    }

    /**
     * Failures older than the window are forgotten, so a few typos spread over days never lock anyone.
     * Reaching the limit locks the e-mail and starts the count again for when the lock ends.
     */
    public void registerFailureAt(LocalDateTime now) {
        if (firstFailureAt == null || !now.isBefore(firstFailureAt.plus(FAILURE_WINDOW))) {
            failedCount = 0;
            firstFailureAt = now;
        }
        failedCount++;

        if (failedCount >= MAX_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION);
            failedCount = 0;
            firstFailureAt = null;
        }
    }

    public Email getEmail() {
        return email;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public LocalDateTime getFirstFailureAt() {
        return firstFailureAt;
    }

    public LocalDateTime getLockedUntil() {
        return lockedUntil;
    }
}
