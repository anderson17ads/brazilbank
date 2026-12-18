package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCredentialEntity;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;

public class OutboundCredentialMapper {
    public static Credential toDomain(JpaCredentialEntity entity) {
        return new Credential(entity.getCustomerId(), entity.getPasswordHash(), entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
