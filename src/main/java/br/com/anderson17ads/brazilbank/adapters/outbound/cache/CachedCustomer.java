package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A customer as it is stored in the cache, in JSON. Kept apart from the domain entity (like JpaCustomerEntity is):
 * the domain stays free of Jackson, and changing a field of the entity does not silently change what is in Redis.
 * The JSON names are the ones of the class this record replaced, so what is already in Redis is still read.
 */
public record CachedCustomer(
        UUID id,
        String name,
        String email,
        String document,
        String phone,

        @JsonProperty("birth_date")
        LocalDate birthDate,

        @JsonProperty("created_at")
        LocalDateTime createdAt,

        @JsonProperty("updated_at")
        LocalDateTime updatedAt,

        @JsonProperty("deleted_at")
        LocalDateTime deletedAt
) {
    public static CachedCustomer from(Customer customer) {
        return new CachedCustomer(
                customer.getId(),
                customer.getName(),
                customer.getEmail().getValue(),
                customer.getDocument().getValue(),
                customer.getPhone(),
                customer.getBirthDate(),
                customer.getCreatedAt(),
                customer.getUpdatedAt(),
                customer.getDeletedAt()
        );
    }

    /**
     * Without this, the record would print every component, including the e-mail and the CPF, wherever the object is
     * logged.
     */
    @Override
    public String toString() {
        return "CachedCustomer[id=" + id + "]";
    }
}
