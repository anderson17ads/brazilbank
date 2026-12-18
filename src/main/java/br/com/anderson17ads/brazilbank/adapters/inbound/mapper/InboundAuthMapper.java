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
        return new LoginCommand(request.getEmail(), request.getPassword());
    }

    public static ChangePasswordCommand toCommand(UUID customerId, ChangePasswordRequest request) {
        return new ChangePasswordCommand(customerId, request.getCurrentPassword(), request.getNewPassword());
    }

    public static LoginResponse toResponse(AccessToken token) {
        LoginResponse response = new LoginResponse();
        response.setAccessToken(token.getValue());
        response.setTokenType(BEARER);
        response.setExpiresIn(token.getExpiration().getSeconds());
        return response;
    }
}
