package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Setter
@Getter
@NoArgsConstructor
public class JpaTransactionEntity {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID accountId;

    @Enumerated(EnumType.STRING)
    private TransactionType type;

    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private LocalDateTime createdAt;
    private UUID transferId;
    private UUID idempotencyKey;
    private LocalDate yieldDate;

    public JpaTransactionEntity(Transaction transaction) {
        this.id = transaction.getId();
        this.accountId = transaction.getAccountId();
        this.type = transaction.getType();
        this.amount = transaction.getAmount().getAmount();
        this.balanceAfter = transaction.getBalanceAfter().getAmount();
        this.createdAt = transaction.getCreatedAt();
        this.transferId = transaction.getTransferId();
        this.idempotencyKey = transaction.getIdempotencyKey();
        this.yieldDate = transaction.getYieldDate();
    }
}
