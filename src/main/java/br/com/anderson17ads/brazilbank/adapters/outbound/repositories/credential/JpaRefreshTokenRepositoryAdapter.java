package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundRefreshTokenMapper;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;

import java.time.LocalDateTime;
import java.util.Optional;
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
    public void revokeAllOfCustomer(UUID customerId, LocalDateTime now) {
        jpaRefreshTokenRepository.revokeAllOfCustomer(customerId, now);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int limit) {
        return jpaRefreshTokenRepository.deleteExpired(now, limit);
    }
}
