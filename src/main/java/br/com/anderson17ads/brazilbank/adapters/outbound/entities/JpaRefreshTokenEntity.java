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
@Table(name = "refresh_tokens")
@Setter
@Getter
@NoArgsConstructor
public class JpaRefreshTokenEntity {
    @Id
    private UUID id;

    private UUID customerId;
    private UUID familyId;
    private String tokenHash;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime revokedAt;
    private String device;
}
