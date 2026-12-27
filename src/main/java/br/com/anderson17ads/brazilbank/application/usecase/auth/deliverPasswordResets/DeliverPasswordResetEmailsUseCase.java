package br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets;

/**
 * Sends the codes of the password resets whose e-mail is due. Called by a scheduler, not by a customer.
 */
public interface DeliverPasswordResetEmailsUseCase {
    /**
     * @return how many were due (sent or not); zero means there is nothing left to send now
     */
    int execute();
}
