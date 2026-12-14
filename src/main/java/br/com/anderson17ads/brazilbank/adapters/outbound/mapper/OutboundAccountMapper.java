package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

public class OutboundAccountMapper {
    public static Account toDomain(JpaAccountEntity entity) {
        return new Account(
                entity.getId(),
                AccountNumber.restore(entity.getNumber()),
                Money.of(entity.getBalance()),
                entity.getCustomerId(),
                entity.getType(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getDeletedAt(),
                entity.getVersion()
        );
    }
}
