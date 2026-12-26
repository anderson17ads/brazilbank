package br.com.anderson17ads.brazilbank.adapters.inbound.security;

import br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession.CheckSessionActiveUseCase;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;
import java.util.UUID;

/**
 * Refuses the access token of a session that was ended (logout, password change or reset, reuse of a refresh token),
 * though the token itself has not expired. Runs after the signature and the expiration were checked.
 * <p>
 * A token without a session is refused: every token this application issues has one.
 */
public class ActiveSessionValidator implements OAuth2TokenValidator<Jwt> {
    private static final OAuth2TokenValidatorResult ENDED = OAuth2TokenValidatorResult.failure(
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session of this token has ended", null)
    );

    private final CheckSessionActiveUseCase checkSessionActiveUseCase;
    private final String sessionClaim;

    /**
     * @param sessionClaim the claim where the issuer writes the session id
     */
    public ActiveSessionValidator(CheckSessionActiveUseCase checkSessionActiveUseCase, String sessionClaim) {
        this.checkSessionActiveUseCase = checkSessionActiveUseCase;
        this.sessionClaim = sessionClaim;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        Optional<UUID> sessionId = sessionIdOf(token);
        if (sessionId.isEmpty() || !checkSessionActiveUseCase.execute(sessionId.get())) {
            return ENDED;
        }
        return OAuth2TokenValidatorResult.success();
    }

    private Optional<UUID> sessionIdOf(Jwt token) {
        String sessionId = token.getClaimAsString(sessionClaim);
        if (sessionId == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(sessionId));
        } catch (IllegalArgumentException notAUuid) {
            return Optional.empty();
        }
    }
}
