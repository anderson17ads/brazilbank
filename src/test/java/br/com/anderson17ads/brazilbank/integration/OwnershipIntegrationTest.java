package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Being logged in is not enough: each customer only reaches what is theirs.
 */
class OwnershipIntegrationTest extends IntegrationTest {

    private static final String API_PACKAGE = "br.com.anderson17ads.brazilbank";

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Autowired
    private CreateTransferUseCase createTransferUseCase;

    @Autowired
    private LoginUseCase loginUseCase;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping endpoints;

    private UUID maria;
    private UUID intruder;
    private UUID account;
    private UUID savings;
    private UUID intruderAccount;
    private UUID transfer;
    private UUID transaction;
    private UUID session;

    @BeforeEach
    void setUp() {
        maria = givenCustomer();
        account = givenAccount(maria, "100.00");
        savings = givenAccount(maria, "0.00");
        intruder = createCustomerUseCase.execute(new CreateCustomerCommand(
                "João Pereira", "joao.pereira@example.com", "12345678909", "11900000000", LocalDate.of(1985, 3, 10),
                PASSWORD
        )).getId();
        intruderAccount = givenAccount(intruder, "5.00");
        transfer = createTransferUseCase.execute(new CreateTransferCommand(
                maria, account, savings, new BigDecimal("10.00"), UUID.randomUUID()
        )).getId();
        transaction = jdbcTemplate.queryForObject(
                "SELECT id FROM transactions WHERE account_id = ?", UUID.class, account
        );
        loginUseCase.execute(new LoginCommand("maria.silva@example.com", PASSWORD));
        session = jdbcTemplate.queryForObject(
                "SELECT family_id FROM refresh_tokens WHERE customer_id = ?", UUID.class, maria
        );
    }

    @Test
    void shouldAnswerNotFoundInEveryEndpointWhenTheResourceBelongsToSomeoneElse() {
        // when: the list comes from the application itself, so a new endpoint is checked too
        List<String> refused = new ArrayList<>();
        List<String> leaked = new ArrayList<>();
        endpoints.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.getBeanType().getName().startsWith(API_PACKAGE)) {
                return;
            }
            for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
                for (String path : mapping.getPatternValues()) {
                    if (path.contains("{")) {
                        HttpStatusCode status = call(intruder, method.name(), withIdsOfMaria(path), "{\"amount\": 1.00}")
                                .getStatus();
                        (HttpStatus.NOT_FOUND.equals(status) ? refused : leaked).add(method + " " + path + " " + status);
                    }
                }
            }
        });

        // then
        assertThat(leaked).isEmpty();
        assertThat(refused).hasSizeGreaterThanOrEqualTo(9);
        assertThat(balanceOf(account)).isEqualTo(Money.of("90.00"));
        assertThat(balanceOf(savings)).isEqualTo(Money.of("10.00"));
        assertThat(count("transactions")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM refresh_tokens WHERE family_id = ? "
                + "AND revoked_at IS NULL", Integer.class, session)).isOne();
    }

    @Test
    void shouldAnswerExactlyAsIfTheResourceDidNotExist() {
        // given
        UUID unknown = UUID.randomUUID();

        // when
        EntityExchangeResult<JsonNode> ofMaria = call(intruder, "GET", "/accounts/" + account + "/transactions", null);
        EntityExchangeResult<JsonNode> missing = call(intruder, "GET", "/accounts/" + unknown + "/transactions", null);

        // then
        assertThat(ofMaria.getStatus()).isEqualTo(missing.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ofMaria.getResponseBody().get("message").asString().replace(account.toString(), "?"))
                .isEqualTo(missing.getResponseBody().get("message").asString().replace(unknown.toString(), "?"));
    }

    @Test
    void shouldNotTakeMoneyFromTheAccountOfSomeoneElse() {
        // when
        HttpStatusCode stealing = transfer(intruder, account, intruderAccount).getStatus();

        // then
        assertThat(stealing).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(balanceOf(account)).isEqualTo(Money.of("90.00"));
        assertThat(balanceOf(intruderAccount)).isEqualTo(Money.of("5.00"));
    }

    @Test
    void shouldSendMoneyToSomeoneElseAndLetBothSidesSeeTheTransfer() {
        // when
        EntityExchangeResult<JsonNode> response = transfer(intruder, intruderAccount, account);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CREATED);
        String location = response.getResponseHeaders().getLocation().toString();
        assertThat(call(intruder, "GET", location, null).getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(call(maria, "GET", location, null).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldOpenAndListOnlyTheAccountsOfWhoIsLoggedIn() {
        // when: the owner comes from the token, whatever the body says
        EntityExchangeResult<JsonNode> opened = call(intruder, "POST", "/accounts", String.format(
                "{\"balance\": 0, \"type\": \"SAVINGS\", \"customer_id\": \"%s\"}", maria
        ));

        // then
        assertThat(opened.getStatus()).isEqualTo(HttpStatus.CREATED);
        assertThat(opened.getResponseBody().get("customer_id").asString()).isEqualTo(intruder.toString());

        JsonNode accounts = call(intruder, "GET", "/accounts", null).getResponseBody();
        assertThat(accounts.get("total_elements").asInt()).isEqualTo(2);
        assertThat(accounts.get("content").findValuesAsString("id"))
                .containsExactly(opened.getResponseBody().get("id").asString(), intruderAccount.toString());
    }

    private String withIdsOfMaria(String path) {
        UUID id;
        if (path.startsWith("/accounts/")) {
            id = account;
        } else if (path.startsWith("/customers/")) {
            id = maria;
        } else if (path.startsWith("/transfers/")) {
            id = transfer;
        } else if (path.startsWith("/auth/sessions/")) {
            id = session;
        } else {
            throw new IllegalStateException("Tell this test which resource of Maria to use in " + path);
        }
        return path.replace("{id}", id.toString()).replace("{transactionId}", transaction.toString());
    }

    private EntityExchangeResult<JsonNode> transfer(UUID customerId, UUID source, UUID target) {
        return call(customerId, "POST", "/transfers", String.format(
                "{\"source_account_id\": \"%s\", \"target_account_id\": \"%s\", \"amount\": 1.00}", source, target
        ));
    }

    private EntityExchangeResult<JsonNode> call(UUID customerId, String method, String path, String body) {
        RestTestClient.RequestBodySpec request = loggedInAs(customerId).method(HttpMethod.valueOf(method)).uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString());
        RestTestClient.RequestHeadersSpec<?> withBody = body == null ? request : request.body(body);
        return withBody.exchange().returnResult(JsonNode.class);
    }
}
