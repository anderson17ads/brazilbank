package br.com.anderson17ads.brazilbank.integration;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One throwaway Redis shared by all integration tests. Same image as docker-compose.yml.
 */
final class RedisContainer {
    private static final String IMAGE = "redis:7.4-alpine";
    static final int PORT = 6379;
    private static final GenericContainer<?> INSTANCE = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(PORT);

    static {
        INSTANCE.start();
    }

    private RedisContainer() {
    }

    static GenericContainer<?> getInstance() {
        return INSTANCE;
    }
}
