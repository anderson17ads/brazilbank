package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

public class OutboundTransactionMapper {
    public static Transaction toDomain(JpaTransactionEntity entity) {
        return new Transaction(
                entity.getId(),
                entity.getAccountId(),
                entity.getType(),
                Money.of(entity.getAmount()),
                Money.of(entity.getBalanceAfter()),
                entity.getCreatedAt(),
                entity.getTransferId(),
                entity.getIdempotencyKey(),
                entity.getYieldDate()
        );
    }
}
