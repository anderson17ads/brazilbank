package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;

import br.com.anderson17ads.brazilbank.domain.customer.Email;

public interface LoginAttemptsRepository {
    /**
     * The attempts of the e-mail, locked until the current unit of work ends: simultaneous logins with the same
     * e-mail wait for their turn, so each failure is counted. Never empty: an e-mail without failures has none.
     */
    LoginAttempts lockByEmail(Email email);

    void save(LoginAttempts attempts);

    /**
     * Forgets the failures after a successful login.
     */
    void deleteByEmail(Email email);

    /**
     * Deletes up to {@code limit} rows that are inactive at {@code now} (see {@link LoginAttempts#isInactiveAt}),
     * skipping rows locked by a login in progress.
     *
     * @return how many were deleted; fewer than the limit means there are no more
     */
    int deleteInactive(LocalDateTime now, int limit);
}
