package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.logging.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every answer carries the id of its log lines, even the ones Spring Security refuses before reaching the API.
 */
class RequestIdIntegrationTest extends IntegrationTest {

    @Autowired
    private RestTestClient withoutToken;

    @Test
    void shouldIdentifyEvenARequestRefusedForLackOfToken() {
        // when
        EntityExchangeResult<String> response = withoutToken.get().uri("/accounts").exchange().returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(UUID.fromString(response.getResponseHeaders().getFirst(RequestIdFilter.HEADER))).isNotNull();
    }

    @Test
    void shouldReturnTheIdSentByTheCaller() {
        // given
        String idOfTheCaller = "gateway-42";

        // when
        EntityExchangeResult<String> response = loggedInAs(givenCustomer()).get().uri("/accounts")
                .header(RequestIdFilter.HEADER, idOfTheCaller)
                .exchange()
                .returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo(idOfTheCaller);
    }
}
