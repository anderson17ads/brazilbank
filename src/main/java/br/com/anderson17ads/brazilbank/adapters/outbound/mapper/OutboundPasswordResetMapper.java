package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaPasswordResetEntity;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;

public final class OutboundPasswordResetMapper {
    private OutboundPasswordResetMapper() {
    }

    public static PasswordReset toDomain(JpaPasswordResetEntity entity) {
        return new PasswordReset(
                entity.getCustomerId(),
                entity.getCodeHash(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getFailedAttempts(),
                entity.getUsedAt(),
                entity.getDeliveryAttempts(),
                entity.getNextDeliveryAt(),
                entity.getDeliveredAt()
        );
    }

    /**
     * @param traceParent not part of the domain: the adapter decides it (see JpaPasswordResetRepositoryAdapter)
     */
    public static JpaPasswordResetEntity toEntity(PasswordReset passwordReset, String traceParent) {
        JpaPasswordResetEntity entity = new JpaPasswordResetEntity();
        entity.setCustomerId(passwordReset.getCustomerId());
        entity.setCodeHash(passwordReset.getCodeHash());
        entity.setCreatedAt(passwordReset.getCreatedAt());
        entity.setExpiresAt(passwordReset.getExpiresAt());
        entity.setFailedAttempts(passwordReset.getFailedAttempts());
        entity.setUsedAt(passwordReset.getUsedAt());
        entity.setDeliveryAttempts(passwordReset.getDeliveryAttempts());
        entity.setNextDeliveryAt(passwordReset.getNextDeliveryAt());
        entity.setDeliveredAt(passwordReset.getDeliveredAt());
        entity.setTraceParent(traceParent);
        return entity;
    }
}
