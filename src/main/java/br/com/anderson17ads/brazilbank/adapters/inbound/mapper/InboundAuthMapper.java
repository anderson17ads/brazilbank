package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ChangePasswordRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ConfirmPasswordResetRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.PasswordResetRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.RefreshTokenRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.SessionResponse;
import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.ListSessionsCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.ResetPasswordCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;

import java.util.UUID;

public class InboundAuthMapper {
    private static final String BEARER = "Bearer";

    /**
     * @param userAgent the User-Agent header, or null: how the device introduces itself, for the list of sessions
     */
    public static LoginCommand toCommand(LoginRequest request, String userAgent) {
        return new LoginCommand(request.email(), request.password(), request.deviceToken(), userAgent);
    }

    public static ListSessionsCommand toListSessionsCommand(UUID customerId, int page, int size) {
        return new ListSessionsCommand(customerId, page, size);
    }

    public static EndSessionCommand toEndSessionCommand(UUID customerId, UUID sessionId) {
        return new EndSessionCommand(customerId, sessionId);
    }

    public static SessionResponse toResponse(ActiveSession session, UUID currentSession) {
        return new SessionResponse(session.id(), session.device(), session.startedAt(), session.lastUsedAt(),
                session.expiresAt(), session.id().equals(currentSession));
    }

    public static ChangePasswordCommand toCommand(UUID customerId, ChangePasswordRequest request) {
        return new ChangePasswordCommand(customerId, request.currentPassword(), request.newPassword());
    }

    public static RequestPasswordResetCommand toCommand(PasswordResetRequest request) {
        return new RequestPasswordResetCommand(request.email());
    }

    public static ResetPasswordCommand toCommand(ConfirmPasswordResetRequest request) {
        return new ResetPasswordCommand(request.email(), request.code(), request.newPassword());
    }

    public static RefreshAccessTokenCommand toRefreshCommand(RefreshTokenRequest request) {
        return new RefreshAccessTokenCommand(request.refreshToken());
    }

    public static LogoutCommand toLogoutCommand(RefreshTokenRequest request) {
        return new LogoutCommand(request.refreshToken());
    }

    public static LoginResponse toResponse(AuthTokens tokens) {
        return new LoginResponse(
                tokens.accessToken().value(),
                BEARER,
                tokens.accessToken().expiration().getSeconds(),
                tokens.refreshToken(),
                tokens.deviceToken()
        );
    }
}
