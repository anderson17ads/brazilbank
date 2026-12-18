package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * What proves the identity of a customer. Holds only the hash of the password, never the password.
 */
public class Credential {
    private final UUID customerId;
    private String passwordHash;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Creates the credential of a new customer, marking when it happened.
     */
    public Credential(UUID customerId, String passwordHash) {
        this(
                Objects.requireNonNull(customerId, "Customer id is required"),
                Objects.requireNonNull(passwordHash, "Password hash is required"),
                LocalDateTime.now(),
                null
        );
    }

    /**
     * Rebuilds a credential that was already recorded.
     */
    public Credential(UUID customerId, String passwordHash, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.customerId = customerId;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * Replaces the password. Checking the current one is up to the caller, who has the hasher.
     */
    public void changePassword(String newPasswordHash) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "Password hash is required");
        this.updatedAt = LocalDateTime.now();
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
