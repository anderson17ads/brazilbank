package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * What proves the identity of a customer. Holds only the hash of the password, never the password.
 */
public class Credential {
    private final UUID customerId;
    private final String passwordHash;
    private final LocalDateTime createdAt;

    /**
     * Creates the credential of a new customer, marking when it happened.
     */
    public Credential(UUID customerId, String passwordHash) {
        this(
                Objects.requireNonNull(customerId, "Customer id is required"),
                Objects.requireNonNull(passwordHash, "Password hash is required"),
                LocalDateTime.now()
        );
    }

    /**
     * Rebuilds a credential that was already recorded.
     */
    public Credential(UUID customerId, String passwordHash, LocalDateTime createdAt) {
        this.customerId = customerId;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
