package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundRefreshTokenMapper;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class JpaRefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private final JpaRefreshTokenRepository jpaRefreshTokenRepository;

    public JpaRefreshTokenRepositoryAdapter(JpaRefreshTokenRepository jpaRefreshTokenRepository) {
        this.jpaRefreshTokenRepository = jpaRefreshTokenRepository;
    }

    @Override
    public void save(RefreshToken token) {
        jpaRefreshTokenRepository.save(OutboundRefreshTokenMapper.toEntity(token));
    }

    @Override
    public Optional<UUID> findCustomerIdByTokenHash(String tokenHash) {
        return jpaRefreshTokenRepository.findCustomerIdByTokenHash(tokenHash);
    }

    @Override
    public Optional<RefreshToken> lockByTokenHash(String tokenHash) {
        return jpaRefreshTokenRepository.findWithLockByTokenHash(tokenHash).map(OutboundRefreshTokenMapper::toDomain);
    }

    @Override
    public void revokeFamily(UUID familyId, LocalDateTime now) {
        jpaRefreshTokenRepository.revokeFamily(familyId, now);
    }

    @Override
    public Set<UUID> revokeAllOfCustomer(UUID customerId, LocalDateTime now) {
        // Read and then changed under the lock of the customer's credential (see RefreshTokenRepository): no session
        // of this customer starts or rotates in between
        Set<UUID> sessions = Set.copyOf(jpaRefreshTokenRepository.findUnrevokedFamilyIdsOfCustomer(customerId));
        jpaRefreshTokenRepository.revokeAllOfCustomer(customerId, now);
        return sessions;
    }

    @Override
    public boolean isSessionRevoked(UUID familyId) {
        return jpaRefreshTokenRepository.existsByFamilyIdAndRevokedAtIsNotNull(familyId);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int limit) {
        return jpaRefreshTokenRepository.deleteExpired(now, limit);
    }
}
