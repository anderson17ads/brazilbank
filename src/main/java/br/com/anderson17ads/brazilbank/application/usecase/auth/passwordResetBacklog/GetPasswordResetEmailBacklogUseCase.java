package br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog;

import java.time.Duration;

/**
 * How late the password reset e-mails are, for the monitoring.
 */
public interface GetPasswordResetEmailBacklogUseCase {
    /**
     * @return how long the oldest e-mail not sent (nor given up) has been waiting; zero when none is waiting
     */
    Duration execute();
}
