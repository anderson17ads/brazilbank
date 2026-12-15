package br.com.anderson17ads.brazilbank.domain.customer;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository {
    Customer save(Customer customer);
    Optional<Customer> findById(UUID id);
    Optional<Customer> findByEmail(Email email);
    boolean existsById(UUID id);
    boolean existsByEmail(Email email);
    boolean existsByDocument(Document document);

    /**
     * Locks the customer until the current unit of work ends, so that operations
     * on the same customer (e.g. opening accounts) run one after the other.
     * Does nothing if the customer does not exist.
     */
    void lockById(UUID id);
}
