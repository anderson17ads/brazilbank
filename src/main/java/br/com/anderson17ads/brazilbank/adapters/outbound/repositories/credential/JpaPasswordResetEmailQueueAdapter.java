package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmail;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * The queue of e-mails is the password_resets table itself: a request is the e-mail to send, so both are saved
 * together and one never exists without the other.
 */
public class JpaPasswordResetEmailQueueAdapter implements PasswordResetEmailQueue {
    private final JpaPasswordResetRepository jpaPasswordResetRepository;

    public JpaPasswordResetEmailQueueAdapter(JpaPasswordResetRepository jpaPasswordResetRepository) {
        this.jpaPasswordResetRepository = jpaPasswordResetRepository;
    }

    @Override
    public List<PasswordResetEmail> findDue(LocalDateTime now, int limit) {
        return jpaPasswordResetRepository.findDue(now, givenUpBefore(now), limit).stream()
                .map(entity -> new PasswordResetEmail(
                        entity.getCustomerId(), entity.getCreatedAt(), entity.getTraceParent()
                ))
                .toList();
    }

    @Override
    public Optional<LocalDateTime> oldestWaitingSince(LocalDateTime now) {
        return jpaPasswordResetRepository.findOldestWaitingSince(givenUpBefore(now));
    }

    /**
     * The same deadline as {@link PasswordReset#isDueForDeliveryAt}: older requests are given up.
     */
    private static LocalDateTime givenUpBefore(LocalDateTime now) {
        return now.minus(PasswordReset.DELIVERY_DEADLINE);
    }
}
