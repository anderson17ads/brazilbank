package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The management port (health, metrics and the operators' jobs): only TLS, the wrong passwords of the operators logged
 * and counted, and the operators file read again when it changes.
 */
@ExtendWith(OutputCaptureExtension.class)
class ManagementPortIntegrationTest extends IntegrationTest {

    private static final String A_RUN = "/actuator/jobs/" + CleanupJobLauncher.NAME + "/999999";

    @Test
    void shouldAnswerOnlyThroughTls() throws Exception {
        // given a client that talks plain HTTP, as before TLS
        HttpClient plain = HttpClient.newHttpClient();
        HttpRequest health = HttpRequest.newBuilder(URI.create("http://localhost:" + managementPort() + "/actuator/health"))
                .build();

        // when
        Throwable refused = catchThrowable(() -> plain.send(health, HttpResponse.BodyHandlers.ofString()));

        // then: no answer, or a refusal; never the health, and never a password read in plain text
        if (refused == null) {
            assertThat(plain.send(health, HttpResponse.BodyHandlers.ofString()).statusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST.value());
        } else {
            assertThat(refused).isInstanceOf(IOException.class);
        }
        assertThat(management().get().uri("/actuator/health").exchange().returnResult(String.class).getStatus())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldNotBeTrustedByAClientThatDoesNotKnowItsAuthority() {
        // when / then: a client that trusts only the authorities of Java refuses the certificate, before sending the
        // operator's password to whoever answers on this port
        assertThatThrownBy(() -> managementClient(ManagementTls.trustingOnlyJava()).get().uri("/actuator/health")
                .exchange()).hasRootCauseInstanceOf(java.security.cert.CertPathBuilderException.class)
                .satisfies(error -> assertThat(error).hasStackTraceContaining(SSLHandshakeException.class.getName()));
    }

    @Test
    void shouldLogAndCountAWrongPasswordOfAnOperator(CapturedOutput output) {
        // given
        double before = failures("true");

        // when
        HttpStatus status = asOperator(OPERATOR_USERNAME, "a-wrong-guess-123");

        // then: the operator and the address, never the password
        assertThat(status).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(failures("true") - before).isEqualTo(1.0);
        assertThat(output).contains("Operator login failed").contains("operator=" + OPERATOR_USERNAME)
                .contains("client_address=").doesNotContain("a-wrong-guess-123");
    }

    @Test
    void shouldNotLogANameThatIsNotOfAnOperator(CapturedOutput output) {
        // given
        double before = failures("false");

        // when: maybe the password, typed in the name field
        asOperator("Typed-My-Password-Here", "anything-at-all-1");

        // then
        assertThat(failures("false") - before).isEqualTo(1.0);
        assertThat(output).contains("Operator login failed").contains("operator=unknown")
                .doesNotContain("Typed-My-Password-Here");
    }

    @Test
    void shouldLetANewOperatorInAndThenOutWithoutARestart() throws IOException {
        // given
        String original = Files.readString(OPERATORS_FILE);
        String password = "only-for-tests-joana-1";
        assertThat(asOperator("joana", password)).isEqualTo(HttpStatus.UNAUTHORIZED);
        try {
            // when joana's line is added
            change(original + "\njoana:" + new BCryptPasswordEncoder(10).encode(password) + "\n");

            // then she gets in (the run does not exist: 404, past the password)
            assertThat(asOperator("joana", password)).isEqualTo(HttpStatus.NOT_FOUND);
        } finally {
            // and when her line is removed, she is out again
            change(original);
        }
        assertThat(asOperator("joana", password)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(asOperator(OPERATOR_USERNAME, OPERATOR_PASSWORD)).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private HttpStatus asOperator(String name, String password) {
        return HttpStatus.valueOf(management().get().uri(A_RUN).headers(headers -> headers.setBasicAuth(name, password))
                .exchange().returnResult(String.class).getStatus().value());
    }

    private double failures(String knownOperator) {
        String metrics = management().get().uri("/actuator/prometheus").exchange().returnResult(String.class)
                .getResponseBody();
        Matcher line = Pattern.compile("brazilbank_operator_login_failures_total\\{[^}]*known_operator=\""
                + knownOperator + "\"[^}]*} (\\S+)").matcher(metrics);
        return line.find() ? Double.parseDouble(line.group(1)) : 0;
    }

    /**
     * Some file systems keep the time of a change in whole seconds: the test moves it on, so the change is seen.
     */
    private static void change(String content) throws IOException {
        FileTime before = Files.getLastModifiedTime(OPERATORS_FILE);
        Files.writeString(OPERATORS_FILE, content);
        Files.setLastModifiedTime(OPERATORS_FILE, FileTime.from(before.toInstant().plusSeconds(1)));
    }
}
