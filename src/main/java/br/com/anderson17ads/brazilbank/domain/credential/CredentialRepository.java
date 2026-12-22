package br.com.anderson17ads.brazilbank.domain.credential;

import java.util.Optional;
import java.util.UUID;

public interface CredentialRepository {
    Credential save(Credential credential);

    Optional<Credential> findByCustomerId(UUID customerId);

    /**
     * The credential, locked until the current unit of work ends. It is the "owner" of the customer's refresh tokens:
     * see {@link RefreshTokenRepository}.
     */
    Optional<Credential> lockByCustomerId(UUID customerId);
}
