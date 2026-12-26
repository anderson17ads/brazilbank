package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Issues signed tokens (JWT). The content is signed, not encrypted: anyone can read it, but not change it.
 * That is why it carries only the customer id and the session id, and no personal data.
 * <p>
 * The session id ({@value #SESSION_CLAIM}) lets a token be refused before it expires, when its session ends (logout,
 * password change): see {@code ActiveSessionValidator}.
 */
public class JwtAccessTokenIssuerAdapter implements AccessTokenIssuer {
    public static final String ISSUER = "brazilbank";
    public static final String SESSION_CLAIM = "sid";
    private static final JwsHeader HEADER = JwsHeader.with(MacAlgorithm.HS256).build();

    private final JwtEncoder jwtEncoder;
    private final Duration expiration;

    public JwtAccessTokenIssuerAdapter(JwtEncoder jwtEncoder, Duration expiration) {
        this.jwtEncoder = jwtEncoder;
        this.expiration = expiration;
    }

    @Override
    public AccessToken issue(UUID customerId, UUID sessionId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(customerId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .claim(SESSION_CLAIM, sessionId.toString())
                .build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(HEADER, claims)).getTokenValue();
        return new AccessToken(token, expiration);
    }
}
