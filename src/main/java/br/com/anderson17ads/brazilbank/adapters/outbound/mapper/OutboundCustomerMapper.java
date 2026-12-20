package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedCustomer;
import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

public class OutboundCustomerMapper {
    public static Customer toDomain(JpaCustomerEntity entity) {
        return new Customer(
                entity.getId(),
                entity.getName(),
                Email.restore(entity.getEmail()),
                Document.restore(entity.getDocument()),
                entity.getPhone(),
                entity.getBirthDate(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getDeletedAt()
        );
    }

    public static Customer toDomain(CachedCustomer cached) {
        return new Customer(
                cached.getId(),
                cached.getName(),
                Email.restore(cached.getEmail()),
                Document.restore(cached.getDocument()),
                cached.getPhone(),
                cached.getBirthDate(),
                cached.getCreatedAt(),
                cached.getUpdatedAt(),
                cached.getDeletedAt()
        );
    }
}
