package br.com.anderson17ads.brazilbank.domain.credential;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Everything that changes the refresh tokens of a customer (refresh, logout, password change) locks the customer's
 * credential first ({@link CredentialRepository#lockByCustomerId}): they take turns, always in the same order, so a
 * token rotated during a password change can never escape the revocation.
 */
public interface RefreshTokenRepository {
    void save(RefreshToken token);

    /**
     * Only whose token it is, without loading it: the caller locks that customer's credential before reading the
     * token itself.
     */
    Optional<UUID> findCustomerIdByTokenHash(String tokenHash);

    /**
     * The token, locked until the current unit of work ends.
     */
    Optional<RefreshToken> lockByTokenHash(String tokenHash);

    /**
     * Ends a session: every token of the family stops working.
     */
    void revokeFamily(UUID familyId, LocalDateTime now);

    /**
     * Ends every session of the customer.
     */
    void revokeAllOfCustomer(UUID customerId, LocalDateTime now);

    /**
     * Deletes up to {@code limit} tokens whose session ended. A session ends at the same moment for all its tokens,
     * so a session is never left half deleted for long, and the used tokens stay while they are still needed to
     * notice a reuse.
     *
     * @return how many were deleted; fewer than the limit means there are no more
     */
    int deleteExpired(LocalDateTime now, int limit);
}
