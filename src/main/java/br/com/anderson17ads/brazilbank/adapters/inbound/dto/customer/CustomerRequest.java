package br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record CustomerRequest(
        @NotBlank(message = "Name cannot be null")
        @Schema(example = "João Pereira")
        String name,

        @NotBlank(message = "Email cannot be null")
        @Schema(example = "joao.pereira@example.com")
        String email,

        @NotBlank(message = "Document cannot be null")
        @Schema(description = "CPF, with or without punctuation", example = "123.456.789-09")
        String document,

        @NotBlank(message = "Phone cannot be null")
        @Schema(example = "11900000000")
        String phone,

        @NotNull(message = "Birth Date cannot be null")
        @JsonProperty("birth_date")
        @Schema(example = "1985-03-10")
        LocalDate birthDate,

        @NotBlank(message = "Password cannot be null")
        @Schema(description = "8 characters or more, up to 72 bytes", example = "my-password-123")
        String password
) {
    /**
     * Without this, the record would print every component, including email, document and password, wherever the object
     * is logged.
     */
    @Override
    public String toString() {
        return "CustomerRequest[name=" + name + ", email=***, document=***, phone=" + phone + ", birthDate="
                + birthDate + ", password=***]";
    }
}
