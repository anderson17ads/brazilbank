package br.com.anderson17ads.brazilbank.integration;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.SslOptions;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.io.File;
import java.net.URISyntaxException;

/**
 * One throwaway Redis shared by all integration tests. Same image, configuration (redis/redis.conf) and start
 * (redis/start.sh) as docker-compose.yml: only TLS, and the API logs in with its user, which can run just the commands
 * of the cache and of the rate limit. A test that needed more would fail here, not only in production.
 *
 * <p>The certificates (src/test/resources/redis-tls) were created by redis/tls/generate-certs.sh, valid for 100
 * years. They are versioned because they are only for tests: valid for localhost, in a container that lives as long
 * as the tests, without the key of their authority.
 */
final class RedisContainer {
    private static final String IMAGE = "redis:7.4-alpine";
    static final int PORT = 6379;
    static final String USERNAME = "brazilbank";
    static final String PASSWORD = "only-for-tests";
    static final String CA_CERT = "redis-tls/ca.crt";
    private static final String CONFIG_DIR = "/usr/local/etc/redis/";
    private static final int READABLE_BY_ALL = 0644;

    // Only in the tests: cleans and inspects what the API's user cannot (FLUSHALL, KEYS). Production has no such user.
    private static final String ADMIN_USERNAME = "test-admin";
    private static final String ADMIN_PASSWORD = "only-for-tests-admin";

    private static final GenericContainer<?> INSTANCE = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withCopyFileToContainer(MountableFile.forHostPath("redis/redis.conf", READABLE_BY_ALL),
                    CONFIG_DIR + "redis.conf")
            .withCopyFileToContainer(MountableFile.forHostPath("redis/start.sh", READABLE_BY_ALL),
                    CONFIG_DIR + "start.sh")
            .withCopyFileToContainer(certificate("ca.crt"), "/tls/ca.crt")
            .withCopyFileToContainer(certificate("redis.crt"), "/tls/redis.crt")
            .withCopyFileToContainer(certificate("redis.key"), "/tls/redis.key")
            .withCreateContainerCmdModifier(command -> command.withUser("redis"))
            .withEnv("REDIS_PASSWORD", PASSWORD)
            .withCommand("sh", CONFIG_DIR + "start.sh",
                    "--user", ADMIN_USERNAME, "on", ">" + ADMIN_PASSWORD, "~*", "&*", "+@all")
            .withExposedPorts(PORT)
            .waitingFor(Wait.forLogMessage(".*Ready to accept connections tls.*", 1));

    private static final StringRedisTemplate ADMIN;

    static {
        INSTANCE.start();
        ADMIN = template(ADMIN_USERNAME, ADMIN_PASSWORD, true);
    }

    private RedisContainer() {
    }

    static GenericContainer<?> getInstance() {
        return INSTANCE;
    }

    /**
     * Redis as the test administrator, for what the API cannot do (e.g. FLUSHALL before each test, KEYS).
     */
    static StringRedisTemplate asAdmin() {
        return ADMIN;
    }

    /**
     * A new client of this Redis, through TLS. {@code trustTheAuthority} false: trusts only the authorities of Java
     * (like a browser), which never signed the certificate of this Redis.
     */
    static StringRedisTemplate template(String username, String password, boolean trustTheAuthority) {
        RedisStandaloneConfiguration server = new RedisStandaloneConfiguration(INSTANCE.getHost(),
                INSTANCE.getMappedPort(PORT));
        server.setUsername(username);
        server.setPassword(password);
        SslOptions.Builder ssl = SslOptions.builder();
        if (trustTheAuthority) {
            ssl.trustManager(resource(CA_CERT));
        }
        LettuceClientConfiguration client = LettuceClientConfiguration.builder()
                .useSsl().and()
                .clientOptions(ClientOptions.builder().sslOptions(ssl.build()).build())
                .build();
        LettuceConnectionFactory connectionFactory = new LettuceConnectionFactory(server, client);
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        return new StringRedisTemplate(connectionFactory);
    }

    private static MountableFile certificate(String name) {
        return MountableFile.forClasspathResource("redis-tls/" + name, READABLE_BY_ALL);
    }

    private static File resource(String path) {
        try {
            return new File(RedisContainer.class.getClassLoader().getResource(path).toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Test resource " + path + " not found", e);
        }
    }
}
