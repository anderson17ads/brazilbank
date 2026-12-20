package br.com.anderson17ads.brazilbank.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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
    private TestRestTemplate publicPort;

    @LocalManagementPort
    private int managementPort;

    @Test
    void shouldServeTheCustomerFromTheCacheAfterTheFirstRead() {
        // given a customer read once
        UUID customerId = givenCustomer();
        getCustomer(customerId);

        // and changed behind the API's back, straight in the database
        jdbcTemplate.update("UPDATE customers SET name = 'Changed In The Database' WHERE id = ?", customerId);

        // when
        ResponseEntity<JsonNode> response = getCustomer(customerId);

        // then the answer comes from the cache, which still has the version it read
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("name").asText()).isEqualTo("Maria Silva");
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
            ResponseEntity<JsonNode> response = getCustomer(customerId);
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

            // then: answered from the database, after waiting only the short Redis timeout
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().path("name").asText()).isEqualTo("Maria Silva");
            assertThat(elapsedMillis).isLessThan(3_000);
        } finally {
            RedisContainer.getInstance().getDockerClient().unpauseContainerCmd(containerId).exec();
        }
    }

    private ResponseEntity<JsonNode> getCustomer(UUID customerId) {
        return loggedInAs(customerId).getForEntity("/customers/" + customerId, JsonNode.class);
    }

    private double cacheGets(String result) {
        String metrics = publicPort.getForObject("http://localhost:" + managementPort + "/actuator/prometheus", String.class);
        Matcher matcher = Pattern
                .compile("(?m)^cache_gets_total\\{(?=[^}]*cache=\"customers\")(?=[^}]*result=\"" + result + "\")[^}]*} (\\S+)$")
                .matcher(metrics);
        assertThat(matcher.find()).as("cache_gets_total of %s", result).isTrue();
        return Double.parseDouble(matcher.group(1));
    }
}
