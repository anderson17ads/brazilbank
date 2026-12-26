package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.inbound.management.JobsEndpoint;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.nio.file.Path;

/**
 * The management endpoints that change something (today, running a job by hand: {@link JobsEndpoint}) require an
 * operator, with HTTP Basic. Health and metrics stay open: monitoring tools read them, and they change nothing.
 * <p>
 * The management port stays in the internal network, but that alone would make anyone there (or anyone who reaches
 * it through a mistake in the network) able to run the jobs. The operator is not a customer: a role in the login
 * token would need administrators in the domain for a single endpoint, so these users exist only for this port.
 * <p>
 * One account per person ({@link OperatorAccounts}), from a file of BCrypt hashes: the log says who ran each job, and
 * removing one person's access removes their line only. There is no default account, as with JWT_SECRET: it would be
 * public in the repository. Checking a password is slow on purpose, which also slows down anyone guessing it.
 */
@Configuration
public class OperatorSecurityConfig {
    static final String ROLE = "OPERATOR";

    /**
     * Read at start (a file that is not right stops the application) and again whenever it changes.
     */
    @Bean
    ReloadingOperatorAccounts operatorAccounts(@Value("${jobs.operators-file}") Path operatorsFile) {
        return new ReloadingOperatorAccounts(operatorsFile, ROLE);
    }

    @Bean
    OperatorLoginFailures operatorLoginFailures(ReloadingOperatorAccounts operatorAccounts, MeterRegistry registry) {
        return new OperatorLoginFailures(operatorAccounts, registry);
    }

    /**
     * Checked before {@link SecurityConfig}'s chain, which would let any management endpoint through.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain operatorSecurityFilterChain(
            HttpSecurity http,
            ReloadingOperatorAccounts operatorAccounts
    ) throws Exception {
        return http
                .securityMatcher(EndpointRequest.to(JobsEndpoint.class))
                .authorizeHttpRequests(requests -> requests.anyRequest().hasRole(ROLE))
                .httpBasic(Customizer.withDefaults())
                // Only for this chain: the customers' chain keeps knowing only tokens
                .userDetailsService(operatorAccounts)
                // The password comes in every request, so the server keeps no session.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF abuses what the browser sends by itself. The scripts that call this port send the password
                // themselves.
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }
}
