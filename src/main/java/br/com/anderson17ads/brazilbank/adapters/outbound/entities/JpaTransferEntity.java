package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transfers")
@Setter
@Getter
@NoArgsConstructor
public class JpaTransferEntity {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID sourceAccountId;
    private UUID targetAccountId;
    private BigDecimal amount;
    private UUID idempotencyKey;
    private LocalDateTime createdAt;

    public JpaTransferEntity(Transfer transfer) {
        this.id = transfer.getId();
        this.sourceAccountId = transfer.getSourceAccountId();
        this.targetAccountId = transfer.getTargetAccountId();
        this.amount = transfer.getAmount().getAmount();
        this.idempotencyKey = transfer.getIdempotencyKey();
        this.createdAt = transfer.getCreatedAt();
    }
}
