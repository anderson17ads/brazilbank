package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A customer as it is stored in the cache, in JSON. Kept apart from the domain entity (like JpaCustomerEntity is):
 * the domain stays free of Jackson, and changing a field of the entity does not silently change what is in Redis.
 *
 * <p>No toString on purpose: it would print the CPF and the e-mail.
 */
@Getter
@Setter
@NoArgsConstructor
public class CachedCustomer {
    private UUID id;
    private String name;
    private String email;
    private String document;
    private String phone;
    @JsonProperty("birth_date")
    private LocalDate birthDate;
    @JsonProperty("created_at")
    private LocalDateTime createdAt;
    @JsonProperty("updated_at")
    private LocalDateTime updatedAt;
    @JsonProperty("deleted_at")
    private LocalDateTime deletedAt;

    public CachedCustomer(Customer customer) {
        this.id = customer.getId();
        this.name = customer.getName();
        this.email = customer.getEmail().getValue();
        this.document = customer.getDocument().getValue();
        this.phone = customer.getPhone();
        this.birthDate = customer.getBirthDate();
        this.createdAt = customer.getCreatedAt();
        this.updatedAt = customer.getUpdatedAt();
        this.deletedAt = customer.getDeletedAt();
    }
}
