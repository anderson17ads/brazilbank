package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ChangePasswordRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ConfirmPasswordResetRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.PasswordResetRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.RefreshTokenRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAuthMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.UUID;

@Tag(name = "Authentication", description = "Login with the e-mail and password of a customer, renewal of the access "
        + "token, logout, password change and password reset")
@RequestMapping(ApiPaths.AUTH)
@RestController
public class AuthController {
    private final LoginUseCase loginUseCase;
    private final RefreshAccessTokenUseCase refreshAccessTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final RequestPasswordResetUseCase requestPasswordResetUseCase;
    private final ResetPasswordUseCase resetPasswordUseCase;

    public AuthController(
            LoginUseCase loginUseCase,
            RefreshAccessTokenUseCase refreshAccessTokenUseCase,
            LogoutUseCase logoutUseCase,
            ChangePasswordUseCase changePasswordUseCase,
            RequestPasswordResetUseCase requestPasswordResetUseCase,
            ResetPasswordUseCase resetPasswordUseCase
    ) {
        this.loginUseCase = loginUseCase;
        this.refreshAccessTokenUseCase = refreshAccessTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
        this.requestPasswordResetUseCase = requestPasswordResetUseCase;
        this.resetPasswordUseCase = resetPasswordUseCase;
    }

    @Operation(summary = "Log in", description = "Returns an access token that identifies the customer for 15 minutes, "
            + "and a refresh token that renews it without the password for 7 days. "
            + "After 5 failures in 15 minutes, the e-mail is locked for 15 minutes, even for the right password. "
            + "The first login on a device also returns a device token: sent with the next logins of the same "
            + "customer, they count failures of their own, so a lock of the e-mail caused by someone else does not "
            + "keep the customer out of this device (which is locked only by its own 5 failures). "
            + "Each address may try 30 logins in 15 minutes, whatever the e-mails. "
            + "The User-Agent header names the session in the list of sessions (GET /auth/sessions).")
    @ApiResponse(responseCode = "200", description = "Logged in", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Wrong e-mail or password")
    @ApiResponse(responseCode = "422", description = "Invalid e-mail format")
    @ApiResponse(responseCode = "429", description = "Too many failed attempts with this e-mail, or from this device "
            + "(locked for 15 minutes), or too many logins from this address. The Retry-After header says how many "
            + "seconds are left")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_LOGIN)
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        return tokens(loginUseCase.execute(InboundAuthMapper.toCommand(request, userAgent)));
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
            + "access tokens of the session stop working too, before they expire. Does not need the access token, "
            + "which may have expired already.")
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
            + "new password. The device tokens and the access tokens already issued, this one included, stop working "
            + "too.")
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

    @Operation(summary = "Ask for a password reset code", description = "Sends an 8-digit code to the e-mail, if it "
            + "belongs to a customer. The code works once, for 15 minutes; a new one can be asked once a minute, and "
            + "replaces the previous. Each address may try 20 requests or codes in 15 minutes.")
    @ApiResponse(responseCode = "202", description = "Request accepted. The answer is the same whether the e-mail "
            + "belongs to a customer or not, so it reveals nothing")
    @ApiResponse(responseCode = "422", description = "Invalid e-mail format")
    @ApiResponse(responseCode = "429", description = "Too many requests from this address. The Retry-After header "
            + "says how many seconds are left")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_PASSWORD_RESET)
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        requestPasswordResetUseCase.execute(InboundAuthMapper.toCommand(request));

        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Choose a new password with the code", description = "Sets a new password with the code sent "
            + "by e-mail, without the current one. After 5 wrong codes, the code stops working: ask for a new one. "
            + "Ends every session of the customer, forgets their device tokens and unlocks the e-mail for logins.")
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "422", description = "Code wrong, expired, already used or tried too many times (the "
            + "answer does not tell which, nor whether the e-mail belongs to a customer), or the new password is invalid")
    @ApiResponse(responseCode = "429", description = "Too many requests from this address. The Retry-After header "
            + "says how many seconds are left")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM)
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ConfirmPasswordResetRequest request) {
        resetPasswordUseCase.execute(InboundAuthMapper.toCommand(request));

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
