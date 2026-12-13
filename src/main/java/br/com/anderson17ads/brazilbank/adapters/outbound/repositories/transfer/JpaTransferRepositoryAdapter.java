package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transfer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransferEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransferMapper;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;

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
}
