package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ChangePasswordRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAuthMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.UUID;

@Tag(name = "Authentication", description = "Login with the e-mail and password of a customer, and password change")
@RequestMapping(ApiPaths.AUTH)
@RestController
public class AuthController {
    private final LoginUseCase loginUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;

    public AuthController(LoginUseCase loginUseCase, ChangePasswordUseCase changePasswordUseCase) {
        this.loginUseCase = loginUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    @Operation(summary = "Log in", description = "Returns a token that identifies the customer. "
            + "After 5 failures in 15 minutes, the e-mail is locked for 15 minutes, even for the right password. "
            + "Each address may try 30 logins in 15 minutes, whatever the e-mails.")
    @ApiResponse(responseCode = "200", description = "Logged in", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Wrong e-mail or password")
    @ApiResponse(responseCode = "422", description = "Invalid e-mail format")
    @ApiResponse(responseCode = "429", description = "Too many failed attempts with this e-mail (locked for 15 minutes), "
            + "or too many logins from this address. The Retry-After header says how many seconds are left")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_LOGIN)
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AccessToken token = loginUseCase.execute(InboundAuthMapper.toCommand(request));

        // A token must not be kept by caches between the client and the server.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(InboundAuthMapper.toResponse(token));
    }

    @Operation(summary = "Change the password", description = "Changes the password of the logged-in customer, who "
            + "confirms the current one. A wrong current password counts as a failed login of the customer's e-mail. "
            + "Tokens issued before the change stay valid until they expire.")
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "422", description = "Current password is wrong, or the new one is invalid "
            + "or the same as the current one")
    @ApiResponse(responseCode = "429", description = "Too many failed attempts with this e-mail: locked for 15 minutes "
            + "(the Retry-After header says how many seconds are left)")
    @PutMapping(ApiPaths.AUTH_PASSWORD)
    public ResponseEntity<Void> changePassword(
            @LoggedInCustomerId UUID customerId,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        changePasswordUseCase.execute(InboundAuthMapper.toCommand(customerId, request));

        return ResponseEntity.noContent().build();
    }
}
