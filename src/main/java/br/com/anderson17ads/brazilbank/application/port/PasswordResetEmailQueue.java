package br.com.anderson17ads.brazilbank.application.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * The password resets whose e-mail was not sent yet. They are kept in the database with the request, so a crash or a
 * mail server down only delays them: nothing waits in memory.
 */
public interface PasswordResetEmailQueue {
    /**
     * Up to {@code limit} e-mails due now, the ones waiting longest first. Not locked: whoever sends one locks the
     * request and checks it is still due.
     */
    List<PasswordResetEmail> findDue(LocalDateTime now, int limit);

    /**
     * When the oldest request whose e-mail was neither sent nor given up was made.
     */
    Optional<LocalDateTime> oldestWaitingSince(LocalDateTime now);
}
