package br.com.anderson17ads.brazilbank.integration;

import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One throwaway RabbitMQ shared by all integration tests. Same image as docker-compose.yml.
 */
final class RabbitContainer {
    private static final String IMAGE = "rabbitmq:4.0-management";
    private static final RabbitMQContainer INSTANCE = new RabbitMQContainer(DockerImageName.parse(IMAGE));

    static {
        INSTANCE.start();
    }

    private RabbitContainer() {
    }

    static RabbitMQContainer getInstance() {
        return INSTANCE;
    }
}
