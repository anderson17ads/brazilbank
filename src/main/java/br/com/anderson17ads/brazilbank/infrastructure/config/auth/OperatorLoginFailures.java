package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Logs and counts each wrong password of an operator on the management port: without it, someone guessing the
 * password of an operator would leave no trace. Spring Security announces every failed login; only the ones with a
 * name and password (HTTP Basic, the operators') are counted here, not the customers' tokens.
 * <p>
 * The password is never logged. The name only when it is of an operator: otherwise it may be a password typed in the
 * wrong field. The address says where the attempt came from (the management port is reached only from inside the
 * network). The metric feeds the OperatorLoginFailures alert.
 */
final class OperatorLoginFailures implements ApplicationListener<AuthenticationFailureBadCredentialsEvent> {
    static final String METRIC = "brazilbank.operator.login.failures";
    private static final Logger log = LoggerFactory.getLogger(OperatorLoginFailures.class);
    private static final String UNKNOWN = "unknown";

    private final ReloadingOperatorAccounts operators;
    private final Counter ofOperators;
    private final Counter ofUnknownNames;

    OperatorLoginFailures(ReloadingOperatorAccounts operators, MeterRegistry registry) {
        this.operators = operators;
        this.ofOperators = counter(registry, true);
        this.ofUnknownNames = counter(registry, false);
    }

    @Override
    public void onApplicationEvent(AuthenticationFailureBadCredentialsEvent event) {
        if (!(event.getAuthentication() instanceof UsernamePasswordAuthenticationToken attempt)) {
            return;
        }
        boolean known = operators.exists(attempt.getName());
        (known ? ofOperators : ofUnknownNames).increment();
        String address = attempt.getDetails() instanceof WebAuthenticationDetails details ? details.getRemoteAddress()
                : UNKNOWN;
        log.warn("Operator login failed: {} {}", kv("operator", known ? attempt.getName() : UNKNOWN),
                kv("client_address", address));
    }

    private static Counter counter(MeterRegistry registry, boolean knownOperator) {
        return Counter.builder(METRIC)
                .description("Wrong passwords on the management port (HTTP Basic of the operators)")
                .tag("known_operator", String.valueOf(knownOperator))
                .register(registry);
    }
}
