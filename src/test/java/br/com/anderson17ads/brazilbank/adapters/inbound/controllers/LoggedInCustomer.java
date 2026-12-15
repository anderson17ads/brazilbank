package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

/**
 * Runs each controller test as if the security filters had already accepted the token of this customer.
 */
class LoggedInCustomer implements BeforeEachCallback, AfterEachCallback {

    static final UUID ID = UUID.randomUUID();

    @Override
    public void beforeEach(ExtensionContext context) {
        Jwt token = Jwt.withTokenValue("token").header("alg", "HS256").subject(ID.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
    }

    @Override
    public void afterEach(ExtensionContext context) {
        SecurityContextHolder.clearContext();
    }
}
