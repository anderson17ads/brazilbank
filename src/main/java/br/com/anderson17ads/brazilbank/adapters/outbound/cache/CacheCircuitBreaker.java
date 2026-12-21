package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.serializer.SerializationException;

import java.time.Duration;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * The circuit breaker in front of the cache. With Redis down, every read would wait for the timeout before going to
 * the database (and log a warning). After a few failures the circuit opens: for a while the cache is not even tried,
 * and reads go straight to the database. Then one read tries Redis again; if it answers, the circuit closes.
 *
 * <pre>
 *   CLOSED ──half of the last 10 calls failed──► OPEN ──after openFor──► HALF_OPEN ──trial works──► CLOSED
 *                                                  ▲                        │
 *                                                  └────the trial fails─────┘
 * </pre>
 */
public final class CacheCircuitBreaker {
    public static final String NAME = "cache";

    private static final Logger log = LoggerFactory.getLogger(CacheCircuitBreaker.class);
    private static final int LAST_CALLS = 10;
    private static final int MINIMUM_CALLS = 5;
    private static final float FAILURE_RATE_PERCENTAGE = 50;

    private CacheCircuitBreaker() {
    }

    /**
     * @param openFor how long the cache is left alone once the circuit opens
     */
    public static CircuitBreaker create(Duration openFor) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(LAST_CALLS)
                .minimumNumberOfCalls(MINIMUM_CALLS)
                .failureRateThreshold(FAILURE_RATE_PERCENTAGE)
                .waitDurationInOpenState(openFor)
                .permittedNumberOfCallsInHalfOpenState(1)
                // An unreadable value is a problem of that entry, not of Redis: one bad customer read many times
                // must not turn the cache off for everybody.
                .ignoreExceptions(SerializationException.class)
                .build();
        CircuitBreaker circuitBreaker = CircuitBreaker.of(NAME, config);
        // One line per change, instead of one warning per request while Redis is down
        circuitBreaker.getEventPublisher().onStateTransition(event -> log.warn("Cache circuit breaker changed state",
                kv("from", event.getStateTransition().getFromState()),
                kv("to", event.getStateTransition().getToState())));
        return circuitBreaker;
    }
}
