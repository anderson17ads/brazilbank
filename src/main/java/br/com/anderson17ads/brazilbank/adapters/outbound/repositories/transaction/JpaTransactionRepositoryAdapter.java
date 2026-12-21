package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundTransactionMapper;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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

    @Override
    public CursorPage<Transaction> findByAccountId(UUID accountId, int size) {
        return toPage(jpaTransactionRepository.findNewest(accountId.toString(), size + 1), size);
    }

    @Override
    public CursorPage<Transaction> findByAccountIdAfter(UUID accountId, PageCursor after, int size) {
        return toPage(jpaTransactionRepository.findOlderThan(
                accountId.toString(), after.getCreatedAt(), after.getId().toString(), size + 1
        ), size);
    }

    /**
     * Asks for one row more than the page: if it comes, there is a next page.
     */
    private static CursorPage<Transaction> toPage(List<JpaTransactionEntity> rows, int size) {
        List<Transaction> transactions = rows.stream()
                .map(OutboundTransactionMapper::toDomain)
                .toList();
        return CursorPage.fromOneMoreThan(transactions, size);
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

    @Override
    public List<Transaction> findByAccountIdMadeSince(UUID accountId, LocalDateTime since) {
        return jpaTransactionRepository.findByAccountIdAndCreatedAtGreaterThanEqual(accountId, since).stream()
                .map(OutboundTransactionMapper::toDomain)
                .toList();
    }
}
