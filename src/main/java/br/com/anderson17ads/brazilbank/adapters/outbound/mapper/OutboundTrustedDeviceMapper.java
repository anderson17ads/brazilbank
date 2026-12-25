package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTrustedDeviceEntity;
import br.com.anderson17ads.brazilbank.domain.credential.LoginFailures;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDevice;

public class OutboundTrustedDeviceMapper {
    public static TrustedDevice toDomain(JpaTrustedDeviceEntity entity) {
        return new TrustedDevice(entity.getId(), entity.getCustomerId(), entity.getTokenHash(), entity.getCreatedAt(),
                entity.getExpiresAt(),
                new LoginFailures(entity.getFailedCount(), entity.getFirstFailureAt(), entity.getLockedUntil()));
    }

    public static JpaTrustedDeviceEntity toEntity(TrustedDevice device) {
        JpaTrustedDeviceEntity entity = new JpaTrustedDeviceEntity();
        entity.setId(device.getId());
        entity.setCustomerId(device.getCustomerId());
        entity.setTokenHash(device.getTokenHash());
        entity.setCreatedAt(device.getCreatedAt());
        entity.setExpiresAt(device.getExpiresAt());
        entity.setFailedCount(device.getFailures().getFailedCount());
        entity.setFirstFailureAt(device.getFailures().getFirstFailureAt());
        entity.setLockedUntil(device.getFailures().getLockedUntil());
        return entity;
    }
}
