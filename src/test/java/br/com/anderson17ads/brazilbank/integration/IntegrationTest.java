package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Base for tests that run the whole application against a real PostgreSQL, with all migrations applied,
 * a real RabbitMQ and a real Redis.
 * They cover what mocks cannot prove: locks, constraints, transactions and queries.
 */
@Tag("integration")
// Spring Boot turns metrics export off in tests; these run the application as it runs in production.
@AutoConfigureMetrics
@AutoConfigureRestTestClient
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.jpa.show-sql=false",
                // Tests publish the outbox themselves, at the right moment
                "outbox.scheduler.enabled=false",
                // Tests launch the savings yield job themselves, for the day they choose
                "savings.yield.scheduler.enabled=false",
                "cleanup.scheduler.enabled=false",
                "password-reset.email.scheduler.enabled=false",
                "jobs.recovery.scheduler.enabled=false",
                "auth.token.secret=only-for-tests-0123456789-0123456789",
                // 32 bytes in Base64, only for the tests
                "cache.encryption-key=b25seS1mb3ItdGVzdHMtMDEyMzQ1Njc4OS0wMTIzNDU="
        }
)
@Import(TestTracing.class)
abstract class IntegrationTest {

    protected static final String PASSWORD = "my-password-123";
    protected static final String OPERATOR_USERNAME = "operator";
    protected static final String OPERATOR_PASSWORD = "only-for-tests-operator";
    protected static final String OTHER_OPERATOR_USERNAME = "maria";
    protected static final String OTHER_OPERATOR_PASSWORD = "only-for-tests-maria-1";
    protected static final Path OPERATORS_FILE = copyOf("src/test/resources/operators-test.htpasswd");

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    private AccessTokenIssuer accessTokenIssuer;

    @Autowired
    private RestTestClient restTestClient;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private CircuitBreaker cacheCircuitBreaker;

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Autowired
    private CreateAccountUseCase createAccountUseCase;

    /**
     * Takes precedence over application.yml and .env: these tests never touch the development environment.
     */
    @DynamicPropertySource
    static void useContainers(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> PostgresContainer.getInstance().getJdbcUrl());
        registry.add("spring.datasource.username", () -> PostgresContainer.getInstance().getUsername());
        registry.add("spring.datasource.password", () -> PostgresContainer.getInstance().getPassword());
        registry.add("spring.rabbitmq.host", () -> RabbitContainer.getInstance().getHost());
        registry.add("spring.rabbitmq.port", () -> RabbitContainer.getInstance().getAmqpPort());
        registry.add("spring.rabbitmq.username", () -> RabbitContainer.getInstance().getAdminUsername());
        registry.add("spring.rabbitmq.password", () -> RabbitContainer.getInstance().getAdminPassword());
        registry.add("spring.data.redis.host", () -> RedisContainer.getInstance().getHost());
        registry.add("spring.data.redis.port", () -> RedisContainer.getInstance().getMappedPort(RedisContainer.PORT));
        registry.add("spring.data.redis.username", () -> RedisContainer.USERNAME);
        registry.add("spring.data.redis.password", () -> RedisContainer.PASSWORD);
        registry.add("spring.ssl.bundle.pem.redis.truststore.certificate", () -> "classpath:" + RedisContainer.CA_CERT);
        // Two operators, each with their own password: a copy of src/test/resources/operators-test.htpasswd, which a
        // test may change (the API reads it again) without touching the original
        registry.add("jobs.operators-file", OPERATORS_FILE::toString);
        // The management port through TLS, with certificates made by management/tls/generate-certs.sh for the tests
        registry.add("spring.ssl.bundle.pem.management.keystore.certificate",
                () -> "classpath:management-tls/management.crt");
        registry.add("spring.ssl.bundle.pem.management.keystore.private-key",
                () -> "classpath:management-tls/management.key");
        registry.add("spring.mail.host", () -> MailpitContainer.getInstance().getHost());
        registry.add("spring.mail.port", () -> MailpitContainer.getInstance().getMappedPort(MailpitContainer.SMTP_PORT));
        registry.add("spring.mail.username", () -> MailpitContainer.USERNAME);
        registry.add("spring.mail.password", () -> MailpitContainer.PASSWORD);
        registry.add("spring.ssl.bundle.pem.mail.truststore.certificate", () -> "classpath:" + MailpitContainer.CA_CERT);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE notifications, outbox_events, transactions, transfers, accounts, refresh_tokens, trusted_devices, "
                + "credentials, customers, "
                + "login_attempts, password_resets, batch_step_execution_context, batch_step_execution, batch_job_execution_context, "
                + "batch_job_execution_params, batch_job_execution, batch_job_instance");
        // The cache, and the counts of the rate limit: every test logs in from the same address, and the counts of one
        // must not refuse the logins of the next. As the test administrator: the API's user cannot run FLUSHALL.
        RedisContainer.asAdmin().execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true);
        // Shared by every test (same Spring context): a test with Redis paused must not leave the cache off for others
        cacheCircuitBreaker.reset();
    }

    protected UUID givenCustomer() {
        return createCustomerUseCase.execute(new CreateCustomerCommand(
                "Maria Silva", "maria.silva@example.com", "52998224725", "11987654321", LocalDate.of(1990, 5, 15),
                PASSWORD
        )).getId();
    }

    protected UUID givenAccount(UUID customerId, String balance) {
        return createAccountUseCase.execute(
                new CreateAccountCommand(new BigDecimal(balance), customerId, AccountType.CHECKING)
        ).getId();
    }

    /**
     * An HTTP client that sends the token of the customer in every request. The token's session was never ended (it
     * does not even exist), so the token works until it expires.
     */
    protected RestTestClient loggedInAs(UUID customerId) {
        return clientWithToken(accessTokenOf(customerId));
    }

    protected String accessTokenOf(UUID customerId) {
        return accessTokenIssuer.issue(customerId, UUID.randomUUID()).value();
    }

    /**
     * An HTTP client of the management port, through TLS, trusting only the authority that signed its certificate:
     * what Prometheus, the Docker healthcheck and the operators' curl do.
     */
    protected RestTestClient management() {
        return managementClient(ManagementTls.trustingTheAuthority());
    }

    protected RestTestClient managementClient(SSLContext tls) {
        HttpClient client = HttpClient.newBuilder().sslContext(tls).build();
        return RestTestClient.bindToServer(new JdkClientHttpRequestFactory(client))
                .baseUrl("https://localhost:" + managementPort)
                .build();
    }

    protected int managementPort() {
        return managementPort;
    }

    private static Path copyOf(String file) {
        try {
            Path copy = Files.createTempFile("operators-", ".htpasswd");
            copy.toFile().deleteOnExit();
            return Files.copy(Path.of(file), copy, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    protected RestTestClient clientWithToken(String token) {
        return restTestClient.mutate()
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
    }

    protected Money balanceOf(UUID accountId) {
        return Money.of(jdbcTemplate.queryForObject(
                "SELECT balance FROM accounts WHERE id = ?", BigDecimal.class, accountId
        ));
    }

    protected int count(String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
