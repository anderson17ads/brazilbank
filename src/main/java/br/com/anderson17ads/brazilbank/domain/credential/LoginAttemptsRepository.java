package br.com.anderson17ads.brazilbank.domain.credential;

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
}
