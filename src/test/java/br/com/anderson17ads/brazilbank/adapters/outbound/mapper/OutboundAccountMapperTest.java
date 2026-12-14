package br.com.anderson17ads.brazilbank.adapters.outbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboundAccountMapperTest {

    @Test
    void shouldKeepAllFieldsWhenMappingJpaEntityToDomain() {
        // given
        JpaAccountEntity entity = new JpaAccountEntity();
        entity.setId(UUID.randomUUID());
        entity.setNumber("3332ba32-a");
        entity.setBalance(new BigDecimal("500.00"));
        entity.setCustomerId(UUID.randomUUID());
        entity.setType(AccountType.CHECKING);
        entity.setCreatedAt(LocalDateTime.of(2025, 9, 30, 1, 7, 5));
        entity.setUpdatedAt(LocalDateTime.of(2025, 10, 1, 8, 0, 0));
        entity.setDeletedAt(LocalDateTime.of(2025, 10, 2, 9, 30, 0));
        entity.setVersion(7L);

        // when
        Account account = OutboundAccountMapper.toDomain(entity);

        // then
        assertThat(account.getId()).isEqualTo(entity.getId());
        assertThat(account.getNumber().getValue()).isEqualTo(entity.getNumber());
        assertThat(account.getBalance()).isEqualTo(Money.of(entity.getBalance()));
        assertThat(account.getCustomerId()).isEqualTo(entity.getCustomerId());
        assertThat(account.getType()).isEqualTo(entity.getType());
        assertThat(account.getCreatedAt()).isEqualTo(entity.getCreatedAt());
        assertThat(account.getUpdatedAt()).isEqualTo(entity.getUpdatedAt());
        assertThat(account.getDeletedAt()).isEqualTo(entity.getDeletedAt());
        assertThat(account.getVersion()).isEqualTo(7L);
    }
}
