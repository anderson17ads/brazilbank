package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets.DeliverPasswordResetEmailsUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends the password reset e-mails that are due, a few seconds after each request. With the mail server down, they
 * wait in the database and the next runs try again.
 */
@Component
@ConditionalOnProperty("password-reset.email.scheduler.enabled")
public class PasswordResetEmailScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetEmailScheduler.class);

    private final DeliverPasswordResetEmailsUseCase deliverPasswordResetEmailsUseCase;

    public PasswordResetEmailScheduler(DeliverPasswordResetEmailsUseCase deliverPasswordResetEmailsUseCase) {
        this.deliverPasswordResetEmailsUseCase = deliverPasswordResetEmailsUseCase;
    }

    /**
     * Batch after batch until none is due: an e-mail that fails is not due again until its retry interval, so the loop
     * always ends.
     */
    @Scheduled(fixedDelayString = "${password-reset.email.scheduler.delay}")
    public void deliverDue() {
        try {
            int due;
            do {
                due = deliverPasswordResetEmailsUseCase.execute();
            } while (due > 0);
        } catch (RuntimeException e) {
            LOGGER.warn("Could not send the password reset e-mails, will retry: {}", e.getClass().getSimpleName());
            RunFailure.markInTrace(e);
        }
    }
}
