package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class Customer {
    private UUID id;
    private String name;
    private Email email;
    private Document document;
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
            Email email,
            Document document,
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
     * Creates a new customer, guaranteeing it starts in a valid state and marking when it was created.
     */
    public Customer(
            String name,
            Email email,
            Document document,
            String phone,
            LocalDate birthDate
    ) {
        this.name = requireText(name, "name");
        this.email = requirePresent(email, "email");
        this.document = requirePresent(document, "document");
        this.phone = requireText(phone, "phone");
        this.birthDate = requireValidBirthDate(birthDate);
        this.createdAt = LocalDateTime.now();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidCustomerException(String.format("Customer %s is required", field));
        }
        return value;
    }

    private static <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw new InvalidCustomerException(String.format("Customer %s is required", field));
        }
        return value;
    }

    private static LocalDate requireValidBirthDate(LocalDate birthDate) {
        requirePresent(birthDate, "birth date");
        if (birthDate.isAfter(LocalDate.now())) {
            throw new InvalidCustomerException("Customer birth date cannot be in the future");
        }
        return birthDate;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Email getEmail() {
        return email;
    }

    public Document getDocument() {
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
