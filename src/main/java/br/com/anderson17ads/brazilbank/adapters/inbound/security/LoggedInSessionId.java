package br.com.anderson17ads.brazilbank.adapters.inbound.security;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fills a {@code UUID} parameter of a controller with the session of the access token (the {@code sid} claim, see
 * {@code JwtAccessTokenIssuerAdapter.SESSION_CLAIM}). Like {@link LoggedInCustomerId}, it comes from the signed token;
 * a token without a session never gets this far ({@code ActiveSessionValidator}).
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "T(java.util.UUID).fromString(getClaimAsString('sid'))", errorOnInvalidType = true)
@Parameter(hidden = true)
public @interface LoggedInSessionId {
}
