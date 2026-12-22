package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import java.time.Duration;
import java.util.Optional;

/**
 * Counts the requests of each key (e.g. a client address) in a time window.
 */
public interface RateLimiter {

    /**
     * Counts one more request of the key.
     *
     * @return empty when the request may go on; otherwise how long the key has to wait
     */
    Optional<Duration> tryAcquire(String key);
}
