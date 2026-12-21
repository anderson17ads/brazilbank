package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "credentials")
@Setter
@Getter
@NoArgsConstructor
public class JpaCredentialEntity {
    @Id
    private UUID customerId;

    private String passwordHash;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public JpaCredentialEntity(Credential credential) {
        this.customerId = credential.getCustomerId();
        this.passwordHash = credential.getPasswordHash();
        this.createdAt = credential.getCreatedAt();
        this.updatedAt = credential.getUpdatedAt();
    }
}
