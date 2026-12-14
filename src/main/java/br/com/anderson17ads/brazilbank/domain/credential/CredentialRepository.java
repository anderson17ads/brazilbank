package br.com.anderson17ads.brazilbank.domain.credential;

import java.util.Optional;
import java.util.UUID;

public interface CredentialRepository {
    Credential save(Credential credential);

    Optional<Credential> findByCustomerId(UUID customerId);
}
