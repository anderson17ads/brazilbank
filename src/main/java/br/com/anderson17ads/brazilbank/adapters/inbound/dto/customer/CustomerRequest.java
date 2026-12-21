package br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Data
public class CustomerRequest {
    @NotBlank(message = "Name cannot be null")
    @Schema(example = "João Pereira")
    private String name;

    @NotBlank(message = "Email cannot be null")
    @Schema(example = "joao.pereira@example.com")
    private String email;

    @NotBlank(message = "Document cannot be null")
    @Schema(description = "CPF, with or without punctuation", example = "123.456.789-09")
    private String document;

    @NotBlank(message = "Phone cannot be null")
    @Schema(example = "11900000000")
    private String phone;

    @NotNull(message = "Birth Date cannot be null")
    @JsonProperty("birth_date")
    @Schema(example = "1985-03-10")
    private LocalDate birthDate;

    @NotBlank(message = "Password cannot be null")
    @Schema(description = "8 characters or more, up to 72 bytes", example = "my-password-123")
    @ToString.Exclude
    private String password;
}
