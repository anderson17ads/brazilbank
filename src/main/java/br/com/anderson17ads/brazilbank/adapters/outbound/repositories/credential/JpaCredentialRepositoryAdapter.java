package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCredentialEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundCredentialMapper;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;

import java.util.Optional;
import java.util.UUID;

public class JpaCredentialRepositoryAdapter implements CredentialRepository {
    private final JpaCredentialRepository jpaCredentialRepository;

    public JpaCredentialRepositoryAdapter(JpaCredentialRepository jpaCredentialRepository) {
        this.jpaCredentialRepository = jpaCredentialRepository;
    }

    @Override
    public Credential save(Credential credential) {
        return OutboundCredentialMapper.toDomain(
                jpaCredentialRepository.save(new JpaCredentialEntity(credential))
        );
    }

    @Override
    public Optional<Credential> findByCustomerId(UUID customerId) {
        return jpaCredentialRepository.findById(customerId).map(OutboundCredentialMapper::toDomain);
    }

    @Override
    public Optional<Credential> lockByCustomerId(UUID customerId) {
        return jpaCredentialRepository.findWithLockByCustomerId(customerId).map(OutboundCredentialMapper::toDomain);
    }
}
