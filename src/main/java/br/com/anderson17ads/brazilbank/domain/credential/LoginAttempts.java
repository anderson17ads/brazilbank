package br.com.anderson17ads.brazilbank.domain.credential;

import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Failed logins of one e-mail, to stop someone from guessing passwords: after too many failures in a short time,
 * the e-mail is locked for a while. It works the same for e-mails that are not customers, so it reveals nothing.
 * <p>
 * Counts the logins that do not come from a trusted device of the customer ({@link TrustedDevice}): those have a
 * count of their own, so whoever locks the e-mail on purpose does not lock the customer out of their own devices.
 */
public class LoginAttempts {
    public static final int MAX_FAILURES = LoginFailures.MAX_FAILURES;
    public static final Duration FAILURE_WINDOW = LoginFailures.FAILURE_WINDOW;
    public static final Duration LOCK_DURATION = LoginFailures.LOCK_DURATION;

    private final Email email;
    private final LoginFailures failures;

    /**
     * Rebuilds the attempts already recorded for the e-mail.
     */
    public LoginAttempts(Email email, int failedCount, LocalDateTime firstFailureAt, LocalDateTime lockedUntil) {
        this.email = Objects.requireNonNull(email, "Email is required");
        this.failures = new LoginFailures(failedCount, firstFailureAt, lockedUntil);
    }

    /**
     * An e-mail without failures.
     */
    public static LoginAttempts none(Email email) {
        return new LoginAttempts(email, 0, null, null);
    }

    public boolean isLockedAt(LocalDateTime now) {
        return failures.isLockedAt(now);
    }

    /**
     * Neither locked nor counting failures: the row holds nothing worth keeping, and an e-mail without a row
     * behaves exactly the same ({@link #none}). The cleanup job deletes these rows.
     */
    public boolean isInactiveAt(LocalDateTime now) {
        return failures.isInactiveAt(now);
    }

    /**
     * How long until the lock ends. Zero when not locked.
     */
    public Duration remainingLockAt(LocalDateTime now) {
        return failures.remainingLockAt(now);
    }

    /**
     * See {@link LoginFailures#registerFailureAt}.
     */
    public void registerFailureAt(LocalDateTime now) {
        failures.registerFailureAt(now);
    }

    public Email getEmail() {
        return email;
    }

    public int getFailedCount() {
        return failures.getFailedCount();
    }

    public LocalDateTime getFirstFailureAt() {
        return failures.getFirstFailureAt();
    }

    public LocalDateTime getLockedUntil() {
        return failures.getLockedUntil();
    }
}
