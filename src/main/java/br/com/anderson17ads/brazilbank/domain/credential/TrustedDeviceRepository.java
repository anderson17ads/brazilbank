package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface TrustedDeviceRepository {
    void save(TrustedDevice device);

    /**
     * The device, locked until the current unit of work ends: simultaneous logins from it take turns, and each
     * failure is counted.
     */
    Optional<TrustedDevice> lockByTokenHash(String tokenHash);

    /**
     * Forgets every device of the customer (password change and reset).
     */
    void deleteAllOfCustomer(UUID customerId);

    /**
     * Deletes up to {@code limit} devices forgotten before {@code now}.
     *
     * @return how many were deleted; fewer than the limit means there are no more
     */
    int deleteExpired(LocalDateTime now, int limit);
}
