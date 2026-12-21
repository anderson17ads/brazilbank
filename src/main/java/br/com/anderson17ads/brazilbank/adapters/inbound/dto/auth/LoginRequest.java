package br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

import jakarta.validation.constraints.NotBlank;

@Data
public class LoginRequest {
    @NotBlank(message = "Email cannot be null")
    @Schema(example = "joao.pereira@example.com")
    private String email;

    @NotBlank(message = "Password cannot be null")
    @Schema(example = "my-password-123")
    @ToString.Exclude
    private String password;
}
