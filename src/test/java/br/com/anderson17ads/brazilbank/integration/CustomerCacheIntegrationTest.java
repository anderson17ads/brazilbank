package br.com.anderson17ads.brazilbank.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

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
    void shouldStoreTheCustomerAsJsonWithATimeToLive() {
        // given
        UUID customerId = givenCustomer();

        // when
        getCustomer(customerId);

        // then: readable with redis-cli, and gone by itself after the time to live (10 minutes)
        String key = "customers::" + customerId;
        assertThat(redis.opsForValue().get(key))
                .startsWith("{")
                .contains("\"name\":\"Maria Silva\"")
                .contains("\"birth_date\":\"1990-05-15\"");
        assertThat(redis.getExpire(key)).isBetween(590L, 600L);
    }

    @Test
    void shouldCountHitsAndMisses() {
        // given
        UUID customerId = givenCustomer();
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
