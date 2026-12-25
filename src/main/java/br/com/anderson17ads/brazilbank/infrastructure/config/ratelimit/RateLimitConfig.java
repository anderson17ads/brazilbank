package br.com.anderson17ads.brazilbank.infrastructure.config.ratelimit;

import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit.RateLimitInterceptor;
import br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit.RateLimiter;
import br.com.anderson17ads.brazilbank.adapters.outbound.ratelimit.RedisRateLimiter;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

/**
 * Limits per client address, in front of the routes where guessing is the risk.
 */
@Configuration
public class RateLimitConfig {
    static final String LOGIN = "login";
    static final String PASSWORD_RESET = "password-reset";
    static final String SIGNUP = "signup";

    /**
     * The same circuit breaker as the cache: it watches Redis, and when Redis fails, it fails for both.
     */
    @Bean
    public RateLimiter loginRateLimiter(
            StringRedisTemplate redis,
            CircuitBreaker cacheCircuitBreaker,
            @Value("${rate-limit.login.max-requests}") int maxRequests,
            @Value("${rate-limit.login.window}") Duration window
    ) {
        return new RedisRateLimiter(redis, cacheCircuitBreaker, LOGIN, maxRequests, window);
    }

    /**
     * One count for both routes: asking for codes and trying them.
     */
    @Bean
    public RateLimiter passwordResetRateLimiter(
            StringRedisTemplate redis,
            CircuitBreaker cacheCircuitBreaker,
            @Value("${rate-limit.password-reset.max-requests}") int maxRequests,
            @Value("${rate-limit.password-reset.window}") Duration window
    ) {
        return new RedisRateLimiter(redis, cacheCircuitBreaker, PASSWORD_RESET, maxRequests, window);
    }

    @Bean
    public RateLimiter signupRateLimiter(
            StringRedisTemplate redis,
            CircuitBreaker cacheCircuitBreaker,
            @Value("${rate-limit.signup.max-requests}") int maxRequests,
            @Value("${rate-limit.signup.window}") Duration window
    ) {
        return new RedisRateLimiter(redis, cacheCircuitBreaker, SIGNUP, maxRequests, window);
    }

    /**
     * A bean method, not this class implementing WebMvcConfigurer: the controller tests (@WebMvcTest) pick up every
     * WebMvcConfigurer class, and would need Redis.
     */
    @Bean
    public WebMvcConfigurer rateLimits(
            RateLimiter loginRateLimiter, RateLimiter passwordResetRateLimiter, RateLimiter signupRateLimiter
    ) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new RateLimitInterceptor(loginRateLimiter))
                        .addPathPatterns(ApiPaths.AUTH + ApiPaths.AUTH_LOGIN);
                registry.addInterceptor(new RateLimitInterceptor(passwordResetRateLimiter))
                        .addPathPatterns(ApiPaths.AUTH + ApiPaths.AUTH_PASSWORD_RESET,
                                ApiPaths.AUTH + ApiPaths.AUTH_PASSWORD_RESET_CONFIRM);
                // Only the exact path: POST /customers, the signup. The routes below it (GET /customers/{id}) need a
                // token, and a customer reading their own data is not limited.
                registry.addInterceptor(new RateLimitInterceptor(signupRateLimiter))
                        .addPathPatterns(ApiPaths.CUSTOMER);
            }
        };
    }
}
