package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.logging.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every answer carries the id of its log lines, even the ones Spring Security refuses before reaching the API.
 */
class RequestIdIntegrationTest extends IntegrationTest {

    @Autowired
    private TestRestTemplate withoutToken;

    @Test
    void shouldIdentifyEvenARequestRefusedForLackOfToken() {
        // when
        ResponseEntity<String> response = withoutToken.getForEntity("/accounts", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(UUID.fromString(response.getHeaders().getFirst(RequestIdFilter.HEADER))).isNotNull();
    }

    @Test
    void shouldReturnTheIdSentByTheCaller() {
        // given
        HttpHeaders headers = new HttpHeaders();
        headers.set(RequestIdFilter.HEADER, "gateway-42");

        // when
        ResponseEntity<String> response = loggedInAs(givenCustomer())
                .exchange("/accounts", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo("gateway-42");
    }
}
