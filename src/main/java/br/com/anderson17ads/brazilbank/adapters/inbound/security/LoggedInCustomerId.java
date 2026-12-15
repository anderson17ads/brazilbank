package br.com.anderson17ads.brazilbank.adapters.inbound.security;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fills a {@code UUID} parameter of a controller with the id of the customer who sent the access token.
 * It comes from the signed token, never from the request, so nobody can pass themselves off as someone else.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "T(java.util.UUID).fromString(subject)", errorOnInvalidType = true)
@Parameter(hidden = true)
public @interface LoggedInCustomerId {
}
