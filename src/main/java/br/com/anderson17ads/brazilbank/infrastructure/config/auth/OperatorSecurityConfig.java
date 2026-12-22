package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.inbound.management.JobsEndpoint;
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
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The management endpoints that change something (today, running a job by hand: {@link JobsEndpoint}) require the
 * operator user, with HTTP Basic. Health and metrics stay open: monitoring tools read them, and they change nothing.
 * <p>
 * The management port stays in the internal network, but that alone would make anyone there (or anyone who reaches
 * it through a mistake in the network) able to run the jobs. The operator is not a customer: a role in the login
 * token would need administrators in the domain for a single endpoint, so this user exists only for this port.
 * <p>
 * Its password has no default, as with JWT_SECRET: it would be public in the repository. It is kept only as a
 * BCrypt hash, and checking it is slow on purpose, which also slows down anyone guessing it.
 */
@Configuration
public class OperatorSecurityConfig {
    static final String ROLE = "OPERATOR";
    static final int MIN_PASSWORD_LENGTH = 16;

    /**
     * Checked before {@link SecurityConfig}'s chain, which would let any management endpoint through.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain operatorSecurityFilterChain(
            HttpSecurity http,
            @Value("${jobs.operator.username}") String username,
            @Value("${jobs.operator.password}") String password
    ) throws Exception {
        return http
                .securityMatcher(EndpointRequest.to(JobsEndpoint.class))
                .authorizeHttpRequests(requests -> requests.anyRequest().hasRole(ROLE))
                .httpBasic(Customizer.withDefaults())
                // Only for this chain: the customers' chain keeps knowing only tokens
                .userDetailsService(operator(username, password))
                // The password comes in every request, so the server keeps no session.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF abuses what the browser sends by itself. The scripts that call this port send the password
                // themselves.
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    static UserDetailsService operator(String username, String password) {
        if (password.isBlank() || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(String.format(
                    "Set JOBS_OPERATOR_PASSWORD (environment or .env file) with at least %d characters. See README.",
                    MIN_PASSWORD_LENGTH
            ));
        }
        PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(encoder.encode(password))
                .roles(ROLE)
                .build());
    }
}
