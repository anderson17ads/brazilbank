package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachedCustomer;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The customer read by id is kept in Redis, as JSON, and the API keeps answering when Redis stops.
 */
class CustomerCacheIntegrationTest extends IntegrationTest {

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private RestTestClient publicPort;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private CircuitBreaker cacheCircuitBreaker;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private UnitOfWork unitOfWork;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private CreateCustomerUseCase createCustomerUseCase;

    @Test
    void shouldServeTheCustomerFromTheCacheAfterTheFirstRead() {
        // given a customer read once
        UUID customerId = givenCustomer();
        getCustomer(customerId);

        // and changed behind the API's back, straight in the database
        jdbcTemplate.update("UPDATE customers SET name = 'Changed In The Database' WHERE id = ?", customerId);

        // when
        EntityExchangeResult<JsonNode> response = getCustomer(customerId);

        // then the answer comes from the cache, which still has the version it read
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody().path("name").asString()).isEqualTo("Maria Silva");
    }

    @Test
    void shouldStoreTheCustomerEncryptedWithATimeToLive() {
        // given
        UUID customerId = givenCustomer();

        // when
        getCustomer(customerId);

        // then: in Redis, not a word of the customer; the API reads it back with the key
        String key = "customers::" + customerId;
        assertThat(new String(rawValue(key), StandardCharsets.ISO_8859_1))
                .doesNotContain("Maria")
                .doesNotContain("maria.silva@example.com")
                .doesNotContain("52998224725")
                .doesNotContain("birth_date");
        assertThat(cachedName(customerId)).isEqualTo("Maria Silva");
        // and gone by itself after the time to live (10 minutes)
        assertThat(redis.getExpire(key)).isBetween(590L, 600L);
    }

    @Test
    void shouldNeverShowACustomerTheDataOfAnotherOnePutInTheirKey() {
        // given two customers in the cache
        UUID maria = givenCustomer();
        UUID joao = createCustomerUseCase.execute(new CreateCustomerCommand(
                "João Pereira", "joao.pereira@example.com", "11144477735", "11900000000", LocalDate.of(1985, 3, 10),
                PASSWORD
        )).getId();
        getCustomer(maria);
        await().atMost(Duration.ofSeconds(5)).until(() -> cachedName(joao) != null);

        // when someone with the password of Redis copies João's encrypted entry into Maria's key
        byte[] joaosEntry = rawValue("customers::" + joao);
        RedisContainer.asAdmin().execute((RedisCallback<Object>) connection ->
                connection.stringCommands().set(("customers::" + maria).getBytes(StandardCharsets.UTF_8), joaosEntry));

        // then Maria still sees only her own data, read from the database
        assertThat(getCustomer(maria).getResponseBody().path("name").asString()).isEqualTo("Maria Silva");
    }

    @Test
    void shouldCountHitsAndMisses() {
        // given a customer not in the cache (saving it wrote it there)
        UUID customerId = givenCustomer();
        removeFromCache(customerId);
        double hitsBefore = cacheGets("hit");
        double missesBefore = cacheGets("miss");

        // when: the first read misses and the second hits
        getCustomer(customerId);
        getCustomer(customerId);

        // then
        assertThat(cacheGets("hit") - hitsBefore).isEqualTo(1.0);
        assertThat(cacheGets("miss") - missesBefore).isEqualTo(1.0);
    }

    @Test
    void shouldWriteTheNewVersionToTheCacheWhenTheCustomerIsSaved() {
        // given a customer in the cache
        UUID customerId = givenCustomer();
        Customer original = customerRepository.findById(customerId).orElseThrow();

        // when a change is saved (no use case changes a customer yet, so straight through the repository)
        unitOfWork.execute(() -> customerRepository.save(renamed(original, "Maria Souza")));

        // then the cache has the new version: changed again behind the API's back, the API still answers from it
        awaitInCache(customerId, "Maria Souza");
        jdbcTemplate.update("UPDATE customers SET name = 'Changed In The Database' WHERE id = ?", customerId);
        assertThat(getCustomer(customerId).getResponseBody().path("name").asString()).isEqualTo("Maria Souza");
    }

    @Test
    void shouldNotLetALateReadPutTheOldVersionBack() {
        // given a read that got the old version from the database, and a change saved meanwhile
        UUID customerId = givenCustomer();
        Customer readBeforeTheChange = customerRepository.findById(customerId).orElseThrow();
        unitOfWork.execute(() -> customerRepository.save(renamed(readBeforeTheChange, "Maria Souza")));
        awaitInCache(customerId, "Maria Souza");

        // when the late read writes what it got, the way the repository does (SET NX in Redis)
        cacheManager.getCache("customers").putIfAbsent(customerId.toString(),
                CachedCustomer.from(readBeforeTheChange, Instant.now().plus(Duration.ofMinutes(10))));

        // then the new version stays
        assertThat(cachedName(customerId)).isEqualTo("Maria Souza");
    }

    @Test
    void shouldReadFromTheDatabaseWhenRedisStopsAnswering() {
        // given a customer already in the cache, and a Redis that stops answering (frozen, connections still open)
        UUID customerId = givenCustomer();
        getCustomer(customerId);
        String containerId = RedisContainer.getInstance().getContainerId();
        RedisContainer.getInstance().getDockerClient().pauseContainerCmd(containerId).exec();
        try {
            // when
            long start = System.nanoTime();
            EntityExchangeResult<JsonNode> response = getCustomer(customerId);
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

            // then: answered from the database, after waiting only the short Redis timeout
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseBody().path("name").asString()).isEqualTo("Maria Silva");
            assertThat(elapsedMillis).isLessThan(3_000);
        } finally {
            RedisContainer.getInstance().getDockerClient().unpauseContainerCmd(containerId).exec();
        }
    }

    @Test
    void shouldStopTryingRedisWhenItKeepsFailing() {
        // given a Redis that stops answering
        UUID customerId = givenCustomer();
        String containerId = RedisContainer.getInstance().getContainerId();
        RedisContainer.getInstance().getDockerClient().pauseContainerCmd(containerId).exec();
        try {
            // when: a few reads wait for the Redis timeout (each one tries to read and to write the cache)
            for (int read = 0; read < 3; read++) {
                assertThat(getCustomer(customerId).getStatus()).isEqualTo(HttpStatus.OK);
            }

            // then: the circuit opens, and the next reads still answer, straight from the database
            assertThat(cacheCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
            assertThat(metric("brazilbank_cache_circuit_open")).isEqualTo(1.0);
            EntityExchangeResult<JsonNode> response = getCustomer(customerId);
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseBody().path("name").asString()).isEqualTo("Maria Silva");
        } finally {
            RedisContainer.getInstance().getDockerClient().unpauseContainerCmd(containerId).exec();
        }
    }

    @Test
    void shouldReportTheCircuitClosedWhenRedisWorks() {
        // when
        getCustomer(givenCustomer());

        // then
        assertThat(metric("brazilbank_cache_circuit_open")).isEqualTo(0.0);
    }

    @Test
    void shouldMeasureTheTimeOfEachRedisCommand() {
        // when: the first read of a customer misses (GET) and writes it to the cache (SET)
        getCustomer(givenCustomer());

        // then: measured by the Redis client itself, one series per command
        assertThat(metric("lettuce_seconds_count", "db_operation=\"GET\"")).isPositive();
        assertThat(metric("lettuce_seconds_count", "db_operation=\"SET\"")).isPositive();
    }

    private static Customer renamed(Customer customer, String name) {
        return new Customer(customer.getId(), name, customer.getEmail(), customer.getDocument(), customer.getPhone(),
                customer.getBirthDate(), customer.getCreatedAt(), customer.getUpdatedAt(), customer.getDeletedAt());
    }

    /**
     * Since Spring Data Redis 4, a put is sent without waiting for the answer: the test waits for it to arrive.
     */
    private void awaitInCache(UUID customerId, String expectedName) {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(cachedName(customerId)).isEqualTo(expectedName));
    }

    /**
     * The name in the cache, read the way the API reads it (decrypted with the key); null when not cached.
     */
    private String cachedName(UUID customerId) {
        CachedCustomer cached = cacheManager.getCache("customers").get(customerId.toString(), CachedCustomer.class);
        return cached == null ? null : cached.name();
    }

    /**
     * The bytes Redis keeps, as anyone with its password would read them.
     */
    private static byte[] rawValue(String key) {
        return RedisContainer.asAdmin().execute((RedisCallback<byte[]>) connection ->
                connection.stringCommands().get(key.getBytes(StandardCharsets.UTF_8)));
    }

    private void removeFromCache(UUID customerId) {
        awaitInCache(customerId, "Maria Silva");
        redis.delete("customers::" + customerId);
    }

    private EntityExchangeResult<JsonNode> getCustomer(UUID customerId) {
        return loggedInAs(customerId).get().uri("/customers/" + customerId).exchange().returnResult(JsonNode.class);
    }

    private double metric(String name) {
        return metric(name, "");
    }

    /**
     * The value of a metric, with a label (e.g. db_operation="GET") anywhere among the others, or with any labels.
     */
    private double metric(String name, String label) {
        Matcher matcher = Pattern
                .compile("(?m)^" + name + "(?:\\{(?=[^}]*" + Pattern.quote(label) + ")[^}]*})? (\\S+)$")
                .matcher(prometheus());
        assertThat(matcher.find()).as("%s{%s}", name, label).isTrue();
        return Double.parseDouble(matcher.group(1));
    }

    private String prometheus() {
        return publicPort.get().uri("http://localhost:" + managementPort + "/actuator/prometheus").exchange()
                .returnResult(String.class).getResponseBody();
    }

    private double cacheGets(String result) {
        String metrics = prometheus();
        Matcher matcher = Pattern
                .compile("(?m)^cache_gets_total\\{(?=[^}]*cache=\"customers\")(?=[^}]*result=\"" + result + "\")[^}]*} (\\S+)$")
                .matcher(metrics);
        assertThat(matcher.find()).as("cache_gets_total of %s", result).isTrue();
        return Double.parseDouble(matcher.group(1));
    }
}
