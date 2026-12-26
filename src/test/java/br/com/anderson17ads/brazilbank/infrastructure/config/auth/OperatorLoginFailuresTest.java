package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class OperatorLoginFailuresTest {

    private static final String OPERATOR_LINE = "operator:$2y$10$5/aF0HFP64rU85/JT3cpg.vN6dVzSFPEUlwV.UbGVZAw2zJNcOmXe";

    @TempDir
    private Path folder;

    private SimpleMeterRegistry registry;
    private OperatorLoginFailures failures;

    @BeforeEach
    void setUp() throws IOException {
        Path file = Files.writeString(folder.resolve("operators.htpasswd"), OPERATOR_LINE);
        registry = new SimpleMeterRegistry();
        failures = new OperatorLoginFailures(new ReloadingOperatorAccounts(file, "OPERATOR"), registry);
    }

    @Test
    void shouldCountAWrongPasswordOfAnOperator() {
        // when
        failures.onApplicationEvent(failed(UsernamePasswordAuthenticationToken.unauthenticated("operator", "guess")));

        // then
        assertThat(count("true")).isEqualTo(1.0);
        assertThat(count("false")).isZero();
    }

    @Test
    void shouldCountANameThatIsNotOfAnyOperatorApart() {
        // when: maybe a password typed in the name field
        failures.onApplicationEvent(failed(UsernamePasswordAuthenticationToken.unauthenticated("s3cret!", "x")));

        // then
        assertThat(count("false")).isEqualTo(1.0);
        assertThat(count("true")).isZero();
    }

    @Test
    void shouldNotCountTheFailuresOfTheCustomersTokens() {
        // when: a wrong access token on the public port, also announced by Spring Security
        failures.onApplicationEvent(failed(new BearerTokenAuthenticationToken("a.b.c")));

        // then
        assertThat(count("true") + count("false")).isZero();
    }

    private double count(String knownOperator) {
        return registry.get(OperatorLoginFailures.METRIC).tag("known_operator", knownOperator).counter().count();
    }

    private static AuthenticationFailureBadCredentialsEvent failed(
            org.springframework.security.core.Authentication attempt
    ) {
        return new AuthenticationFailureBadCredentialsEvent(attempt, new BadCredentialsException("Bad credentials"));
    }
}
