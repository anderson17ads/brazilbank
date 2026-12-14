package br.com.anderson17ads.brazilbank.integration;

import org.testcontainers.containers.PostgreSQLContainer;

/**
 * One throwaway PostgreSQL shared by all integration tests (starting one per class would be slow).
 * Testcontainers removes it when the tests finish. Same image as docker-compose.yml.
 */
final class PostgresContainer {
    private static final String IMAGE = "postgres:14";
    private static final PostgreSQLContainer<?> INSTANCE = new PostgreSQLContainer<>(IMAGE);

    static {
        INSTANCE.start();
    }

    private PostgresContainer() {
    }

    static PostgreSQLContainer<?> getInstance() {
        return INSTANCE;
    }
}
