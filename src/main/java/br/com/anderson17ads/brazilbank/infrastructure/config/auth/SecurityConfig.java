package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.infrastructure.exception.UnauthorizedEntryPoint;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.firewall.HttpStatusRequestRejectedHandler;
import org.springframework.security.web.firewall.RequestRejectedHandler;

/**
 * Closed by default: every endpoint requires a token, except the ones listed here.
 * A new endpoint is therefore born protected, even if nobody remembers this class.
 */
@Configuration
public class SecurityConfig {
    private static final String[] DOCUMENTATION = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            UnauthorizedEntryPoint unauthorizedEntryPoint
    ) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        // Refresh and logout carry their own proof (the refresh token), and are used when the
                        // access token has expired.
                        .requestMatchers(HttpMethod.POST, ApiPaths.CUSTOMER, ApiPaths.AUTH + ApiPaths.AUTH_LOGIN,
                                ApiPaths.AUTH + ApiPaths.AUTH_REFRESH, ApiPaths.AUTH + ApiPaths.AUTH_LOGOUT,
                                ApiPaths.AUTH + ApiPaths.AUTH_PASSWORD_RESET,
                                ApiPaths.AUTH + ApiPaths.AUTH_PASSWORD_RESET_CONFIRM).permitAll()
                        .requestMatchers(HttpMethod.GET, DOCUMENTATION).permitAll()
                        // Health and metrics, for monitoring tools. They answer only on the management port, which
                        // is never published to the internet (see management.server.port). The jobs endpoint never
                        // gets here: OperatorSecurityConfig's chain, checked first, requires the operator user.
                        .requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll()
                        // The error page that answers a refused request (e.g. a suspicious address). Since Spring
                        // Security 6, the internal forward to it also goes through these rules; without this line, a
                        // 400 would become a 401. A client asking for /error directly still needs a token.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> { })
                        .authenticationEntryPoint(unauthorizedEntryPoint))
                // The token comes in every request, so the server keeps no session.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF abuses cookies, which the browser sends by itself. It never sends the token by itself.
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    /**
     * Suspicious addresses (e.g. "//accounts" or "/accounts;x=1") are refused with 400. The default would be an error 500.
     */
    @Bean
    public RequestRejectedHandler requestRejectedHandler() {
        return new HttpStatusRequestRejectedHandler();
    }

    @Bean
    public UnauthorizedEntryPoint unauthorizedEntryPoint(ObjectMapper objectMapper) {
        return new UnauthorizedEntryPoint(objectMapper);
    }
}
