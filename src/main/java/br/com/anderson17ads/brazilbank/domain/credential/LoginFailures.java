package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Failed logins counted in a window: too many in a short time lock for a while. The same rule for the attempts of an
 * e-mail ({@link LoginAttempts}) and for those of a trusted device ({@link TrustedDevice}).
 */
public final class LoginFailures {
    public static final int MAX_FAILURES = 5;
    public static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private int failedCount;
    private LocalDateTime firstFailureAt;
    private LocalDateTime lockedUntil;

    /**
     * Rebuilds the failures already recorded.
     */
    public LoginFailures(int failedCount, LocalDateTime firstFailureAt, LocalDateTime lockedUntil) {
        this.failedCount = failedCount;
        this.firstFailureAt = firstFailureAt;
        this.lockedUntil = lockedUntil;
    }

    public static LoginFailures none() {
        return new LoginFailures(0, null, null);
    }

    public boolean isLockedAt(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * Neither locked nor counting failures: the same as {@link #none}.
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
     * Reaching the limit locks and starts the count again for when the lock ends.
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
