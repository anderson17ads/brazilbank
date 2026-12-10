package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class Customer {
    private UUID id;
    private String name;
    private String email;
    private String document;
    private String phone;
    private LocalDate birthDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    /**
     * Rebuilds a customer that already exists (e.g. loaded from the database).
     * No validation here: persisted data must always be readable, even if rules change later.
     */
    public Customer(
            UUID id,
            String name,
            String email,
            String document,
            String phone,
            LocalDate birthDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime deletedAt
    ) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.document = document;
        this.phone = phone;
        this.birthDate = birthDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }

    /**
     * Creates a new customer, guaranteeing it starts in a valid state.
     */
    public Customer(
            String name,
            String email,
            String document,
            String phone,
            LocalDate birthDate
    ) {
        this.name = requireText(name, "name");
        this.email = requireText(email, "email");
        this.document = requireText(document, "document");
        this.phone = requireText(phone, "phone");
        this.birthDate = requireValidBirthDate(birthDate);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidCustomerException(String.format("Customer %s is required", field));
        }
        return value;
    }

    private static LocalDate requireValidBirthDate(LocalDate birthDate) {
        if (birthDate == null) {
            throw new InvalidCustomerException("Customer birth date is required");
        }
        if (birthDate.isAfter(LocalDate.now())) {
            throw new InvalidCustomerException("Customer birth date cannot be in the future");
        }
        return birthDate;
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

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getDocument() {
        return document;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getBirthDate() {
        return birthDate;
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
