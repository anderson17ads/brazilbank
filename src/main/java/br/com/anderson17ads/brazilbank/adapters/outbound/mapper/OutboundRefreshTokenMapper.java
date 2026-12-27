package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaRefreshTokenEntity;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;

public class OutboundRefreshTokenMapper {
    public static RefreshToken toDomain(JpaRefreshTokenEntity entity) {
        return new RefreshToken(entity.getId(), entity.getCustomerId(), entity.getFamilyId(), entity.getTokenHash(),
                entity.getCreatedAt(), entity.getExpiresAt(), entity.getUsedAt(), entity.getRevokedAt(),
                entity.getDevice());
    }

    public static JpaRefreshTokenEntity toEntity(RefreshToken token) {
        JpaRefreshTokenEntity entity = new JpaRefreshTokenEntity();
        entity.setId(token.getId());
        entity.setCustomerId(token.getCustomerId());
        entity.setFamilyId(token.getFamilyId());
        entity.setTokenHash(token.getTokenHash());
        entity.setCreatedAt(token.getCreatedAt());
        entity.setExpiresAt(token.getExpiresAt());
        entity.setUsedAt(token.getUsedAt());
        entity.setRevokedAt(token.getRevokedAt());
        entity.setDevice(token.getDevice());
        return entity;
    }
}
