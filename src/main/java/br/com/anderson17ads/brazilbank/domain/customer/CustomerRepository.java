package br.com.anderson17ads.brazilbank.domain.customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository {
    Customer save(Customer customer);
    Optional<Customer> findById(UUID id);
    boolean existsById(UUID id);
    boolean existsByEmail(String email);
    List<Customer> findAll();

    /**
     * Locks the customer until the current unit of work ends, so that operations
     * on the same customer (e.g. opening accounts) run one after the other.
     * Does nothing if the customer does not exist.
     */
    void lockById(UUID id);
}
