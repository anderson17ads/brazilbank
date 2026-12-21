package br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record CustomerResponse(
        UUID id,
        String name,
        String email,
        String document,
        String phone,

        @JsonProperty("birth_date")
        LocalDate birthDate,

        @JsonProperty("created_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime createdAt,

        @JsonProperty("updated_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime updatedAt,

        @JsonProperty("deleted_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime deletedAt
) {
    /**
     * Without this, the record would print every component, including email and document, wherever the object is
     * logged.
     */
    @Override
    public String toString() {
        return "CustomerResponse[id=" + id + ", name=" + name + ", email=***, document=***, phone=" + phone
                + ", birthDate=" + birthDate + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + ", deletedAt="
                + deletedAt + "]";
    }
}
