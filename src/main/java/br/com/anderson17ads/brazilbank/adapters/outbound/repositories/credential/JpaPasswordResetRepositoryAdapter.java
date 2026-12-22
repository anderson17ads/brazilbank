package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundPasswordResetMapper;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class JpaPasswordResetRepositoryAdapter implements PasswordResetRepository {
    private final JpaPasswordResetRepository jpaPasswordResetRepository;

    public JpaPasswordResetRepositoryAdapter(JpaPasswordResetRepository jpaPasswordResetRepository) {
        this.jpaPasswordResetRepository = jpaPasswordResetRepository;
    }

    /**
     * The customer id is the primary key, so saving a new request over an old one updates the same row.
     */
    @Override
    public void save(PasswordReset passwordReset) {
        jpaPasswordResetRepository.save(OutboundPasswordResetMapper.toEntity(passwordReset));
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
