package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.inbound.security.ActiveSessionValidator;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.JwtAccessTokenIssuerAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession.CheckSessionActiveUseCase;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Configuration
public class TokenConfig {
    private static final String HMAC_SHA_256 = "HmacSHA256";
    private static final int MIN_SECRET_BYTES = 32;

    /**
     * Whoever knows this key can log in as anyone. There is no default value on purpose: it would be public
     * in the repository, so the application refuses to start without one.
     */
    @Bean
    public SecretKey tokenSigningKey(@Value("${auth.token.secret}") String secret) {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(String.format(
                    "Set JWT_SECRET (environment or .env file) with at least %d characters. See README.", MIN_SECRET_BYTES
            ));
        }
        return new SecretKeySpec(key, HMAC_SHA_256);
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey tokenSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(tokenSigningKey));
    }

    /**
     * Accepts only tokens signed with our key, issued by this application, not expired and of a session that was not
     * ended. The session is asked only about a token that passed the other checks: an expired or forged token never
     * costs a lookup.
     */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey tokenSigningKey, CheckSessionActiveUseCase checkSessionActiveUseCase) {
        OAuth2TokenValidator<Jwt> signedByUs = JwtValidators.createDefaultWithIssuer(JwtAccessTokenIssuerAdapter.ISSUER);
        OAuth2TokenValidator<Jwt> activeSession = new ActiveSessionValidator(
                checkSessionActiveUseCase, JwtAccessTokenIssuerAdapter.SESSION_CLAIM
        );

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(tokenSigningKey).build();
        decoder.setJwtValidator(token -> {
            OAuth2TokenValidatorResult result = signedByUs.validate(token);
            return result.hasErrors() ? result : activeSession.validate(token);
        });
        return decoder;
    }

    @Bean
    public AccessTokenIssuer accessTokenIssuer(
            JwtEncoder jwtEncoder,
            @Value("${auth.token.expiration}") Duration expiration
    ) {
        return new JwtAccessTokenIssuerAdapter(jwtEncoder, expiration);
    }
}
