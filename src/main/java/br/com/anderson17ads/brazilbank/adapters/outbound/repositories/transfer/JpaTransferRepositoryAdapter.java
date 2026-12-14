package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transfer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransferEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransferMapper;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;

import java.util.Optional;
import java.util.UUID;

public class JpaTransferRepositoryAdapter implements TransferRepository {
    private final JpaTransferRepository jpaTransferRepository;

    public JpaTransferRepositoryAdapter(JpaTransferRepository jpaTransferRepository) {
        this.jpaTransferRepository = jpaTransferRepository;
    }

    @Override
    public Transfer save(Transfer transfer) {
        JpaTransferEntity saved = jpaTransferRepository.save(new JpaTransferEntity(transfer));
        return OutboundTransferMapper.toDomain(saved);
    }

    @Override
    public Optional<Transfer> findById(UUID id) {
        return jpaTransferRepository.findById(id).map(OutboundTransferMapper::toDomain);
    }

    @Override
    public Optional<Transfer> findBySourceAccountIdAndIdempotencyKey(UUID sourceAccountId, UUID idempotencyKey) {
        return jpaTransferRepository.findBySourceAccountIdAndIdempotencyKey(sourceAccountId, idempotencyKey)
                .map(OutboundTransferMapper::toDomain);
    }
}
