package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaPasswordResetEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundPasswordResetMapper;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class JpaPasswordResetRepositoryAdapter implements PasswordResetRepository {
    private final JpaPasswordResetRepository jpaPasswordResetRepository;
    private final OutboxTracing outboxTracing;

    public JpaPasswordResetRepositoryAdapter(
            JpaPasswordResetRepository jpaPasswordResetRepository, OutboxTracing outboxTracing
    ) {
        this.jpaPasswordResetRepository = jpaPasswordResetRepository;
        this.outboxTracing = outboxTracing;
    }

    /**
     * The customer id is the primary key, so saving a new request over an old one updates the same row.
     * <p>
     * A new request records the trace of the operation that made it (the customer's request), as an event in the
     * outbox does: its e-mail, sent later by the scheduler, shows up in the same trace. Later changes (a try of the
     * e-mail, a wrong code) keep it.
     */
    @Override
    public void save(PasswordReset passwordReset) {
        String traceParent = passwordReset.getDeliveryAttempts() == 0
                ? outboxTracing.currentTraceParent()
                : jpaPasswordResetRepository.findById(passwordReset.getCustomerId())
                        .map(JpaPasswordResetEntity::getTraceParent).orElse(null);
        jpaPasswordResetRepository.save(OutboundPasswordResetMapper.toEntity(passwordReset, traceParent));
    }

    @Override
    public Optional<PasswordReset> lockByCustomerId(UUID customerId) {
        return jpaPasswordResetRepository.findWithLockByCustomerId(customerId)
                .map(OutboundPasswordResetMapper::toDomain);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int limit) {
        return jpaPasswordResetRepository.deleteExpired(now, limit);
    }
}
