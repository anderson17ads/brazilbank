package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.outbound.security.JwtAccessTokenIssuerAdapter;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
     * Accepts only tokens signed with our key, issued by this application and not expired.
     */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey tokenSigningKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(tokenSigningKey).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(JwtAccessTokenIssuerAdapter.ISSUER));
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
