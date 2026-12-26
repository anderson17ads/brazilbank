package br.com.anderson17ads.brazilbank.integration;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class LoginIntegrationTest extends IntegrationTest {

    @Autowired
    private RestTestClient http;

    @Autowired
    private SecretKey tokenSigningKey;

    @Test
    void shouldIssueSignedTokenThatIdentifiesTheCustomer() {
        // given
        UUID customerId = givenCustomer();

        // when
        EntityExchangeResult<JsonNode> response = login("Maria.Silva@example.com", PASSWORD);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        String token = response.getResponseBody().get("access_token").asString();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(tokenSigningKey).build();
        Jwt jwt = decoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo(customerId.toString());
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
        // only ids, no personal data: the customer, and the session of this login (refused once it ends)
        assertThat(jwt.getClaims()).containsOnlyKeys("iss", "sub", "iat", "exp", "sid");
        assertThat(jwt.getClaimAsString("sid")).isEqualTo(
                jdbcTemplate.queryForObject("SELECT family_id FROM refresh_tokens", UUID.class).toString());

        // a token with any change is refused
        String header = token.substring(0, token.indexOf('.') + 1);
        String tampered = header + "x" + token.substring(header.length() + 1);
        assertThatThrownBy(() -> decoder.decode(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void shouldAnswerTheSameWhenPasswordIsWrongOrEmailIsUnknown() {
        // given
        givenCustomer();

        // when
        EntityExchangeResult<JsonNode> wrongPassword = login("maria.silva@example.com", "another-password");
        EntityExchangeResult<JsonNode> unknownEmail = login("nobody@example.com", PASSWORD);

        // then
        assertThat(wrongPassword.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unknownEmail.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrongPassword.getResponseBody().get("message")).isEqualTo(unknownEmail.getResponseBody().get("message"));
    }

    @Test
    void shouldStoreOnlyTheHashAndNeverLogThePassword(CapturedOutput output) {
        // given
        givenCustomer();
        login("maria.silva@example.com", PASSWORD);

        // then
        String stored = jdbcTemplate.queryForObject("SELECT password_hash FROM credentials", String.class);
        assertThat(stored).startsWith("{bcrypt}").doesNotContain(PASSWORD);
        assertThat(output).doesNotContain(PASSWORD).doesNotContain(stored);
    }

    @Test
    void shouldNotRegisterTheCustomerWhenTheCredentialCannotBeSaved() {
        // given
        jdbcTemplate.execute("ALTER TABLE credentials ADD CONSTRAINT refuse_everything CHECK (false)");

        try {
            // when / then
            assertThatThrownBy(this::givenCustomer).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(count("customers")).isZero();
        } finally {
            jdbcTemplate.execute("ALTER TABLE credentials DROP CONSTRAINT refuse_everything");
        }
    }

    private EntityExchangeResult<JsonNode> login(String email, String password) {
        String body = String.format("{\"email\": \"%s\", \"password\": \"%s\"}", email, password);
        return http.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .returnResult(JsonNode.class);
    }
}
