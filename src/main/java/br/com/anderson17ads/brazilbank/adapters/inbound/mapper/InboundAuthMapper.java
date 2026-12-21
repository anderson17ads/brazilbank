package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.ChangePasswordRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;

import java.util.UUID;

public class InboundAuthMapper {
    private static final String BEARER = "Bearer";

    public static LoginCommand toCommand(LoginRequest request) {
        return new LoginCommand(request.email(), request.password());
    }

    public static ChangePasswordCommand toCommand(UUID customerId, ChangePasswordRequest request) {
        return new ChangePasswordCommand(customerId, request.currentPassword(), request.newPassword());
    }

    public static LoginResponse toResponse(AccessToken token) {
        return new LoginResponse(
                token.value(),
                BEARER,
                token.expiration().getSeconds()
        );
    }
}
