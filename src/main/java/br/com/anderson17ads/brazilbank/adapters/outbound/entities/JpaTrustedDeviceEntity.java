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
@Table(name = "trusted_devices")
@Setter
@Getter
@NoArgsConstructor
public class JpaTrustedDeviceEntity {
    @Id
    private UUID id;

    private UUID customerId;
    private String tokenHash;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private int failedCount;
    private LocalDateTime firstFailureAt;
    private LocalDateTime lockedUntil;
}
