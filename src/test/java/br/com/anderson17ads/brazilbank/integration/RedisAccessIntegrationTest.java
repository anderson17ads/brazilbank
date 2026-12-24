package br.com.anderson17ads.brazilbank.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertPathBuilderException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * What Redis lets in (redis/redis.conf, the same file as docker-compose.yml): only TLS, and only the API's user, with
 * only the keys and commands of the cache and of the rate limit. The other integration tests prove that this is enough
 * for the API: the cache and the rate limit work through this same user.
 */
class RedisAccessIntegrationTest extends IntegrationTest {
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

    // The API's own client: the same user, password and TLS configuration as the application
    @Autowired
    private StringRedisTemplate redis;

    @Test
    void shouldRefuseAConnectionWithoutTls() throws IOException {
        // given a client that talks plain text, as before TLS
        try (Socket socket = new Socket(RedisContainer.getInstance().getHost(),
                RedisContainer.getInstance().getMappedPort(RedisContainer.PORT))) {
            socket.setSoTimeout((int) READ_TIMEOUT.toMillis());

            // when
            socket.getOutputStream().write("PING\r\n".getBytes(StandardCharsets.US_ASCII));

            // then: no answer, Redis only speaks TLS on its port
            assertThat(answer(socket.getInputStream())).doesNotContain("PONG");
        }
    }

    @Test
    void shouldRefuseTheConnectionWhenTheCertificateIsNotFromTheTrustedAuthority() {
        // given a client that trusts only the authorities that come with Java, which never signed this certificate
        StringRedisTemplate trustingOthers = RedisContainer.template(RedisContainer.USERNAME, RedisContainer.PASSWORD,
                false);

        // when / then: refused before the password is sent, as the API would refuse an impostor Redis
        assertThatThrownBy(() -> trustingOthers.opsForValue().get("customers::any"))
                .rootCause().isInstanceOf(CertPathBuilderException.class);
    }

    @Test
    void shouldRefuseTheDefaultUserEvenWithThePasswordOfTheApi() {
        // given the password alone, without the user: Redis takes it as the default user, which is off
        StringRedisTemplate withoutUser = RedisContainer.template(null, RedisContainer.PASSWORD, true);

        // when / then
        assertThatThrownBy(() -> withoutUser.opsForValue().get("customers::any"))
                .rootCause().hasMessageContaining("WRONGPASS");
    }

    @Test
    void shouldNotLetTheApiEraseOrReconfigureRedis() {
        // when / then: a leaked password reads the cache, but cannot erase or reconfigure Redis
        assertThatThrownBy(() -> redis.execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true)).rootCause().hasMessageContaining("NOPERM");
        assertThatThrownBy(() -> redis.execute(connection -> connection.serverCommands().getConfig("*"), true))
                .rootCause().hasMessageContaining("NOPERM");
        assertThatThrownBy(() -> redis.keys("*"))
                .rootCause().hasMessageContaining("NOPERM");
    }

    @Test
    void shouldNotLetTheApiReachKeysOutsideTheCacheAndTheRateLimit() {
        // given a key of something else in the same Redis
        RedisContainer.asAdmin().opsForValue().set("sessions::someone", "secret");

        // when / then
        assertThatThrownBy(() -> redis.opsForValue().get("sessions::someone"))
                .rootCause().hasMessageContaining("NOPERM");
        assertThatThrownBy(() -> redis.opsForValue().set("sessions::someone", "changed"))
                .rootCause().hasMessageContaining("NOPERM");
    }

    @Test
    void shouldLetTheApiUseTheKeysOfTheCache() {
        // when
        redis.opsForValue().set("customers::test", "value", Duration.ofMinutes(1));

        // then
        assertThat(redis.opsForValue().get("customers::test")).isEqualTo("value");
    }

    /**
     * What came back before Redis closed the connection or the timeout: empty when nothing did.
     */
    private static String answer(InputStream input) {
        byte[] buffer = new byte[64];
        try {
            int read = input.read(buffer);
            return read < 0 ? "" : new String(buffer, 0, read, StandardCharsets.US_ASCII);
        } catch (IOException closedOrSilent) {
            return "";
        }
    }
}
