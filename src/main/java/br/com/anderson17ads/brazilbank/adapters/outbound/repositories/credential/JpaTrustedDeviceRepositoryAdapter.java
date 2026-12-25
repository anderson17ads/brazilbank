package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTrustedDeviceMapper;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDevice;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class JpaTrustedDeviceRepositoryAdapter implements TrustedDeviceRepository {
    private final JpaTrustedDeviceRepository jpaTrustedDeviceRepository;

    public JpaTrustedDeviceRepositoryAdapter(JpaTrustedDeviceRepository jpaTrustedDeviceRepository) {
        this.jpaTrustedDeviceRepository = jpaTrustedDeviceRepository;
    }

    @Override
    public void save(TrustedDevice device) {
        jpaTrustedDeviceRepository.save(OutboundTrustedDeviceMapper.toEntity(device));
    }

    @Override
    public Optional<TrustedDevice> lockByTokenHash(String tokenHash) {
        return jpaTrustedDeviceRepository.findWithLockByTokenHash(tokenHash).map(OutboundTrustedDeviceMapper::toDomain);
    }

    @Override
    public void deleteAllOfCustomer(UUID customerId) {
        jpaTrustedDeviceRepository.deleteAllOfCustomer(customerId);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int limit) {
        return jpaTrustedDeviceRepository.deleteExpired(now, limit);
    }
}
