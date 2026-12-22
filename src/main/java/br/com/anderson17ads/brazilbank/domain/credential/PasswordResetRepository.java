package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetRepository {
    /**
     * Saves the request, replacing the customer's previous one.
     */
    void save(PasswordReset passwordReset);

    /**
     * The customer's request, locked until the current unit of work ends: simultaneous tries with the same code take
     * turns, so every wrong one is counted.
     */
    Optional<PasswordReset> lockByCustomerId(UUID customerId);

    /**
     * Deletes up to {@code limit} requests that can no longer be used nor block a new one (expired).
     *
     * @return how many were deleted; fewer than the limit means there are no more
     */
    int deleteExpired(LocalDateTime now, int limit);
}
