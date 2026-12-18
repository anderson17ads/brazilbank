package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransactionMapper;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaTransactionRepositoryAdapter implements TransactionRepository {
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final JpaTransactionRepository jpaTransactionRepository;

    public JpaTransactionRepositoryAdapter(JpaTransactionRepository jpaTransactionRepository) {
        this.jpaTransactionRepository = jpaTransactionRepository;
    }

    @Override
    public Transaction save(Transaction transaction) {
        JpaTransactionEntity saved = jpaTransactionRepository.save(new JpaTransactionEntity(transaction));
        return OutboundTransactionMapper.toDomain(saved);
    }

    @Override
    public PageResult<Transaction> findByAccountId(UUID accountId, int page, int size) {
        Page<JpaTransactionEntity> result = jpaTransactionRepository.findByAccountId(
                accountId,
                PageRequest.of(page, size, NEWEST_FIRST)
        );

        List<Transaction> content = result.getContent()
                .stream()
                .map(OutboundTransactionMapper::toDomain)
                .collect(Collectors.toList());

        return new PageResult<>(content, page, size, result.getTotalElements());
    }

    @Override
    public Optional<Transaction> findByIdAndAccountId(UUID id, UUID accountId) {
        return jpaTransactionRepository.findByIdAndAccountId(id, accountId).map(OutboundTransactionMapper::toDomain);
    }

    @Override
    public Optional<Transaction> findByAccountIdAndIdempotencyKey(UUID accountId, UUID idempotencyKey) {
        return jpaTransactionRepository.findByAccountIdAndIdempotencyKey(accountId, idempotencyKey)
                .map(OutboundTransactionMapper::toDomain);
    }

    @Override
    public boolean existsYieldByAccountIdAndYieldDate(UUID accountId, LocalDate yieldDate) {
        return jpaTransactionRepository.existsByAccountIdAndYieldDate(accountId, yieldDate);
    }
}
