package br.com.anderson17ads.brazilbank.application.port;

import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;

/**
 * Delivers the code of a password reset to the customer.
 */
public interface PasswordResetSender {
    /**
     * Waits for the mail server. Never called during a customer's request: the time of the answer would tell who is
     * a customer.
     *
     * @param traceParent of the request that asked for the code (see {@link PasswordResetEmail}); may be null
     * @return whether the mail server accepted the e-mail; when not, it is tried again later
     */
    boolean send(Email to, String code, Duration validFor, String traceParent);
}
