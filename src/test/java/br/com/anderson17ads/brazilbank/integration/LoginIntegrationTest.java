package br.com.anderson17ads.brazilbank.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
    private TestRestTemplate restTemplate;

    @Autowired
    private SecretKey tokenSigningKey;

    @Test
    void shouldIssueSignedTokenThatIdentifiesTheCustomer() {
        // given
        UUID customerId = givenCustomer();

        // when
        ResponseEntity<JsonNode> response = login("Maria.Silva@example.com", PASSWORD);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = response.getBody().get("access_token").asText();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(tokenSigningKey).build();
        Jwt jwt = decoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo(customerId.toString());
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(1));
        assertThat(jwt.getClaims()).containsOnlyKeys("iss", "sub", "iat", "exp");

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
        ResponseEntity<JsonNode> wrongPassword = login("maria.silva@example.com", "another-password");
        ResponseEntity<JsonNode> unknownEmail = login("nobody@example.com", PASSWORD);

        // then
        assertThat(wrongPassword.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unknownEmail.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrongPassword.getBody().get("message")).isEqualTo(unknownEmail.getBody().get("message"));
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

    private ResponseEntity<JsonNode> login(String email, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"email\": \"%s\", \"password\": \"%s\"}", email, password);
        return restTemplate.postForEntity("/auth/login", new HttpEntity<>(body, headers), JsonNode.class);
    }
}
