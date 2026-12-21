package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import lombok.*;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "accounts")
@Setter
@Getter
@NoArgsConstructor
public class JpaAccountEntity {
    @Id
    @GeneratedValue
    private UUID id;

    private String number;
    private BigDecimal balance;
    private UUID customerId;
    @Enumerated(EnumType.STRING)
    private AccountType type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    @Version
    private Long version;

    public JpaAccountEntity(Account account) {
        this.id = account.getId();
        this.number = account.getNumber().getValue();
        this.balance = account.getBalance().getAmount();
        this.customerId = account.getCustomerId();
        this.type = account.getType();
        this.createdAt = account.getCreatedAt();
        this.updatedAt = account.getUpdatedAt();
        this.deletedAt = account.getDeletedAt();
        this.version = account.getVersion();
    }
}
