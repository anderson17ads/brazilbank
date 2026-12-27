package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "password_resets")
@Setter
@Getter
@NoArgsConstructor
public class JpaPasswordResetEntity {
    @Id
    private UUID customerId;

    private String codeHash;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private int failedAttempts;
    private LocalDateTime usedAt;
    private int deliveryAttempts;
    private LocalDateTime nextDeliveryAt;
    private LocalDateTime deliveredAt;
    private String traceParent;
}
