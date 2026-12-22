package br.com.anderson17ads.brazilbank.integration;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * One throwaway mail server shared by all integration tests. Same image as docker-compose.yml, and, like it, it
 * requires a login: the e-mails really leave through SMTP and are read back through Mailpit's HTTP API.
 */
final class MailpitContainer {
    private static final String IMAGE = "axllent/mailpit:v1.35.1";
    static final int SMTP_PORT = 1025;
    static final int HTTP_PORT = 8025;
    static final String USERNAME = "brazilbank";
    static final String PASSWORD = "only-for-tests-mail";
    private static final GenericContainer<?> INSTANCE = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withEnv("MP_SMTP_AUTH", USERNAME + ":" + PASSWORD)
            .withEnv("MP_SMTP_AUTH_ALLOW_INSECURE", "true")
            .withExposedPorts(SMTP_PORT, HTTP_PORT)
            .waitingFor(Wait.forHttp("/livez").forPort(HTTP_PORT));

    static {
        INSTANCE.start();
    }

    private MailpitContainer() {
    }

    static GenericContainer<?> getInstance() {
        return INSTANCE;
    }

    static String apiUrl() {
        return "http://" + INSTANCE.getHost() + ":" + INSTANCE.getMappedPort(HTTP_PORT) + "/api/v1";
    }
}
