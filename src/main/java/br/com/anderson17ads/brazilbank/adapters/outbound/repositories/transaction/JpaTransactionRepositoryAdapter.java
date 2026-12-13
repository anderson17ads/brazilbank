package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransactionMapper;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

public class JpaTransactionRepositoryAdapter implements TransactionRepository {
    private final JpaTransactionRepository jpaTransactionRepository;

    public JpaTransactionRepositoryAdapter(JpaTransactionRepository jpaTransactionRepository) {
        this.jpaTransactionRepository = jpaTransactionRepository;
    }

    @Override
    public Transaction save(Transaction transaction) {
        JpaTransactionEntity saved = jpaTransactionRepository.save(new JpaTransactionEntity(transaction));
        return OutboundTransactionMapper.toDomain(saved);
    }
}
