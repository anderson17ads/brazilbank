package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransferEntity;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

public class OutboundTransferMapper {
    public static Transfer toDomain(JpaTransferEntity entity) {
        return new Transfer(
                entity.getId(),
                entity.getSourceAccountId(),
                entity.getTargetAccountId(),
                Money.of(entity.getAmount()),
                entity.getIdempotencyKey(),
                entity.getCreatedAt()
        );
    }
}
