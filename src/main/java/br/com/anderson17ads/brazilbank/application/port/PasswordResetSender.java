package br.com.anderson17ads.brazilbank.application.port;

import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;

/**
 * Delivers the code of a password reset to the customer.
 */
public interface PasswordResetSender {
    /**
     * Returns before the message is delivered: the time of the answer must not depend on whether a message was sent,
     * or it would tell who is a customer.
     */
    void send(Email to, String code, Duration validFor);
}
