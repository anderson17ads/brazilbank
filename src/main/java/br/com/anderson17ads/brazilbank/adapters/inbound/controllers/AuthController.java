package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ChangePasswordRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.RefreshTokenRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAuthMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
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

@Tag(name = "Authentication", description = "Login with the e-mail and password of a customer, renewal of the access "
        + "token, logout and password change")
@RequestMapping(ApiPaths.AUTH)
@RestController
public class AuthController {
    private final LoginUseCase loginUseCase;
    private final RefreshAccessTokenUseCase refreshAccessTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;

    public AuthController(
            LoginUseCase loginUseCase,
            RefreshAccessTokenUseCase refreshAccessTokenUseCase,
            LogoutUseCase logoutUseCase,
            ChangePasswordUseCase changePasswordUseCase
    ) {
        this.loginUseCase = loginUseCase;
        this.refreshAccessTokenUseCase = refreshAccessTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    @Operation(summary = "Log in", description = "Returns an access token that identifies the customer for 15 minutes, "
            + "and a refresh token that renews it without the password for 7 days. "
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
        return tokens(loginUseCase.execute(InboundAuthMapper.toCommand(request)));
    }

    @Operation(summary = "Renew the access token", description = "Exchanges the refresh token for a new access token "
            + "and a new refresh token. Each refresh token works once: using one a second time ends the session "
            + "(someone else has it), and every device of that session has to log in again.")
    @ApiResponse(responseCode = "200", description = "New tokens", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Refresh token unknown, already used, revoked (logout or "
            + "password change) or expired: log in again")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_REFRESH)
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return tokens(refreshAccessTokenUseCase.execute(InboundAuthMapper.toRefreshCommand(request)));
    }

    @Operation(summary = "Log out", description = "Ends the session of the refresh token, on this device only. The "
            + "access token already issued works until it expires (15 minutes at most): the client throws it away. "
            + "Does not need the access token, which may have expired already.")
    @ApiResponse(responseCode = "204", description = "Session ended, or it had already ended (the answer is the "
            + "same for any token, so it reveals nothing)")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_LOGOUT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        logoutUseCase.execute(InboundAuthMapper.toLogoutCommand(request));

        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Change the password", description = "Changes the password of the logged-in customer, who "
            + "confirms the current one. A wrong current password counts as a failed login of the customer's e-mail. "
            + "Ends every session of the customer (all refresh tokens), on every device: they log in again with the "
            + "new password. Access tokens already issued work until they expire (15 minutes at most).")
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

    /**
     * Tokens must not be kept by caches between the client and the server.
     */
    private static ResponseEntity<LoginResponse> tokens(AuthTokens tokens) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(InboundAuthMapper.toResponse(tokens));
    }
}
