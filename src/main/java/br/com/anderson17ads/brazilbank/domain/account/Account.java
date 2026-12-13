package br.com.anderson17ads.brazilbank.domain.account;

import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAccountException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InvalidAmountException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class Account {
    private static final int MONEY_SCALE = 2;

    private UUID id;
    private String number;
    private BigDecimal balance;
    private UUID customerId;
    private AccountType type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Long version;

    /**
     * Rebuilds an account that already exists (e.g. loaded from the database).
     * No validation here: persisted data must always be readable, even if rules change later.
     *
     * @param version optimistic-lock version; detects concurrent changes to the same account
     */
    public Account(
        UUID id,
        String number,
        BigDecimal balance,
        UUID customerId,
        AccountType type,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime deletedAt,
        Long version
    ) {
        this.id = id;
        this.number = number;
        this.balance = balance;
        this.customerId = customerId;
        this.type = type;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
        this.version = version;
    }

    /**
     * Opens a new account, guaranteeing it starts in a valid state and marking when it was opened.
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
        this.createdAt = LocalDateTime.now();
    }

    public void deposit(BigDecimal amount) {
        requireOpen();
        requireValidAmount(amount, "Deposit");
        this.balance = this.balance.add(amount);
        this.updatedAt = LocalDateTime.now();
    }

    public void withdraw(BigDecimal amount) {
        requireOpen();
        requireValidAmount(amount, "Withdrawal");
        if (this.balance.compareTo(amount) < 0) {
            throw new InsufficientBalanceException(this.id, this.balance, amount);
        }
        this.balance = this.balance.subtract(amount);
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Closes the account (soft delete): its history stays available, but it accepts no more movements.
     * Only an account with zero balance can be closed, so no money is ever left behind.
     */
    public void close() {
        requireOpen();
        if (this.balance.compareTo(BigDecimal.ZERO) != 0) {
            throw new AccountHasBalanceException(this.id, this.balance);
        }
        LocalDateTime now = LocalDateTime.now();
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public boolean isClosed() {
        return this.deletedAt != null;
    }

    private void requireOpen() {
        if (isClosed()) {
            throw new AccountClosedException(this.id);
        }
    }

    private static void requireValidAmount(BigDecimal amount, String operation) {
        if (amount == null) {
            throw new InvalidAmountException(String.format("%s amount is required", operation));
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException(String.format("%s amount must be greater than zero", operation));
        }
        if (amount.scale() > MONEY_SCALE) {
            throw new InvalidAmountException(
                    String.format("%s amount must have at most %d decimal places", operation, MONEY_SCALE)
            );
        }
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

    public Long getVersion() {
        return version;
    }
}
