package br.com.anderson17ads.brazilbank.integration;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * One throwaway mail server shared by all integration tests. Same image as docker-compose.yml, and, like it, it
 * requires a login and STARTTLS: the e-mails really leave through SMTP with TLS and are read back through Mailpit's
 * HTTP API.
 *
 * <p>The certificates (src/test/resources/mailpit-tls) were created by mailpit/tls/generate-certs.sh, valid for 100
 * years, as the ones of Redis. Its "chaos" makes the server refuse e-mails on demand, to prove they are tried again.
 */
final class MailpitContainer {
    private static final String IMAGE = "axllent/mailpit:v1.35.1";
    static final int SMTP_PORT = 1025;
    static final int HTTP_PORT = 8025;
    static final String USERNAME = "brazilbank";
    static final String PASSWORD = "only-for-tests-mail";
    static final String CA_CERT = "mailpit-tls/ca.crt";
    private static final int READABLE_BY_ALL = 0644;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private static final GenericContainer<?> INSTANCE = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withCopyFileToContainer(certificate("mailpit.crt"), "/tls/mailpit.crt")
            .withCopyFileToContainer(certificate("mailpit.key"), "/tls/mailpit.key")
            .withEnv("MP_SMTP_AUTH", USERNAME + ":" + PASSWORD)
            .withEnv("MP_SMTP_TLS_CERT", "/tls/mailpit.crt")
            .withEnv("MP_SMTP_TLS_KEY", "/tls/mailpit.key")
            .withEnv("MP_SMTP_REQUIRE_STARTTLS", "true")
            .withEnv("MP_ENABLE_CHAOS", "true")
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

    /**
     * From now on, every e-mail is refused (451, "try again later"), as by a mail server in trouble.
     */
    static void refuseEveryEmail() {
        chaos("{\"Recipient\": {\"ErrorCode\": 451, \"Probability\": 100}}");
    }

    static void acceptEveryEmail() {
        chaos("{\"Recipient\": {\"ErrorCode\": 451, \"Probability\": 0}}");
    }

    private static void chaos(String triggers) {
        try {
            HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(apiUrl() + "/chaos"))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(triggers)).build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Mailpit chaos refused: " + response.body());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static MountableFile certificate(String name) {
        return MountableFile.forClasspathResource("mailpit-tls/" + name, READABLE_BY_ALL);
    }
}
