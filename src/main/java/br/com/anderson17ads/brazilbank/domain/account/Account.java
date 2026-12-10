package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAccountException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class Account {
    private UUID id;
    private String number;
    private BigDecimal balance;
    private UUID customerId;
    private AccountType type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    /**
     * Rebuilds an account that already exists (e.g. loaded from the database).
     * No validation here: persisted data must always be readable, even if rules change later.
     */
    public Account(
        UUID id,
        String number,
        BigDecimal balance,
        UUID customerId,
        AccountType type,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime deletedAt
    ) {
        this.id = id;
        this.number = number;
        this.balance = balance;
        this.customerId = customerId;
        this.type = type;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }

    /**
     * Opens a new account, guaranteeing it starts in a valid state.
     */
    public Account(
        String number,
        BigDecimal balance,
        UUID customerId,
        AccountType type
    ) {
        this.number = requireNumber(number);
        this.balance = requireValidInitialBalance(balance);
        this.customerId = requirePresent(customerId, "customer id");
        this.type = requirePresent(type, "type");
    }

    private static String requireNumber(String number) {
        if (number == null || number.trim().isEmpty()) {
            throw new InvalidAccountException("Account number is required");
        }
        return number;
    }

    private static BigDecimal requireValidInitialBalance(BigDecimal balance) {
        requirePresent(balance, "initial balance");
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAccountException("Account initial balance cannot be negative");
        }
        return balance;
    }

    private static <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw new InvalidAccountException(String.format("Account %s is required", field));
        }
        return value;
    }

    public void create() {
        this.createdAt = LocalDateTime.now();
    }

    public void update() {
        this.updatedAt = LocalDateTime.now();
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public AccountType getType() {
        return type;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }
}
