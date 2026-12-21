package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.outbound.security.JwtAccessTokenIssuerAdapter;
import com.fasterxml.jackson.databind.JsonNode;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who gets past the door: only requests with a token that this application issued and that is still valid.
 */
class AccessTokenIntegrationTest extends IntegrationTest {

    private static final String API_PACKAGE = "br.com.anderson17ads.brazilbank";

    @Autowired
    private TestRestTemplate withoutToken;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping endpoints;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldRequireTokenInEveryEndpointExceptRegistrationAndLogin() {
        // when: the list comes from the application itself, so a new endpoint is checked too
        List<String> open = new ArrayList<>();
        List<String> closed = new ArrayList<>();
        endpoints.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.getBeanType().getName().startsWith(API_PACKAGE)) {
                return;
            }
            for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
                for (String path : mapping.getPatternValues()) {
                    String url = path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                    HttpStatusCode status = withoutToken.exchange(
                            url, HttpMethod.valueOf(method.name()), HttpEntity.EMPTY, String.class
                    ).getStatusCode();
                    (HttpStatus.UNAUTHORIZED.equals(status) ? closed : open).add(method + " " + path);
                }
            }
        });

        // then
        assertThat(open).containsExactlyInAnyOrder("POST /customers", "POST /auth/login");
        assertThat(closed).isNotEmpty();
    }

    @Test
    void shouldExplainTheRefusalInTheSameFormatAsTheOtherErrors() {
        // when
        ResponseEntity<JsonNode> response = withoutToken.getForEntity("/accounts", JsonNode.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
        assertThat(response.getBody().get("status").asInt()).isEqualTo(401);
        assertThat(response.getBody().get("message").asText()).isEqualTo("Missing, invalid or expired access token");
        assertThat(response.getBody().get("errors")).isEmpty();
        assertThat(response.getBody().has("timestamp")).isTrue();
    }

    @Test
    void shouldAcceptValidTokenWithoutCreatingSession() {
        // when
        ResponseEntity<JsonNode> response = loggedInAs(customerId)
                .getForEntity("/customers/{id}", JsonNode.class, customerId);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().containsKey(HttpHeaders.SET_COOKIE)).isFalse();
    }

    @Test
    void shouldStillDescribeUnknownRoutesToWhoIsLoggedIn() {
        // when
        ResponseEntity<JsonNode> response = loggedInAs(customerId).getForEntity("/unknown", JsonNode.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("message").asText()).isEqualTo("No endpoint GET /unknown.");
    }

    @Test
    void shouldAnswerBadRequestWhenAddressIsSuspicious() {
        // when
        ResponseEntity<String> response = loggedInAs(customerId).getForEntity("/accounts;x=1", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldAnswerMethodNotAllowedWhenRouteDoesNotAcceptTheMethod() {
        // when
        ResponseEntity<String> response = loggedInAs(customerId).getForEntity("/customers", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getHeaders().getAllow()).containsExactly(HttpMethod.POST);
    }

    @Test
    void shouldRefuseExpiredToken() {
        Instant issuedAt = Instant.now().minusSeconds(7200);

        assertRefused(token(jwtEncoder, JwtAccessTokenIssuerAdapter.ISSUER, issuedAt));
    }

    @Test
    void shouldRefuseTokenFromAnotherIssuer() {
        assertRefused(token(jwtEncoder, "another-application", Instant.now()));
    }

    @Test
    void shouldRefuseTokenSignedWithAnotherKey() {
        byte[] anotherKey = "another-key-0123456789-0123456789".getBytes(StandardCharsets.UTF_8);
        JwtEncoder forger = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(anotherKey, "HmacSHA256")));

        assertRefused(token(forger, JwtAccessTokenIssuerAdapter.ISSUER, Instant.now()));
    }

    @Test
    void shouldRefuseTokenWithoutSignature() {
        String payload = token(jwtEncoder, JwtAccessTokenIssuerAdapter.ISSUER, Instant.now()).split("\\.")[1];
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));

        assertRefused(header + "." + payload + ".");
    }

    private void assertRefused(String token) {
        ResponseEntity<JsonNode> response = clientWithToken(token)
                .getForEntity("/customers/{id}", JsonNode.class, customerId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private String token(JwtEncoder encoder, String issuer, Instant issuedAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(customerId.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(3600))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
