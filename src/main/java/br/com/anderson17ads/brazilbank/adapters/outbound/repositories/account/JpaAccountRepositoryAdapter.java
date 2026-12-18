package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundAccountMapper;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaAccountRepositoryAdapter implements AccountRepository {
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final JpaAccountRepository jpaAccountRepository;

    public JpaAccountRepositoryAdapter(JpaAccountRepository jpaAccountRepository) {
        this.jpaAccountRepository = jpaAccountRepository;
    }

    @Override
    public Account save(Account account) {
        JpaAccountEntity saved = jpaAccountRepository.save(new JpaAccountEntity(account));
        return OutboundAccountMapper.toDomain(saved);
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return jpaAccountRepository.findById(id).map(OutboundAccountMapper::toDomain);
    }

    @Override
    public Optional<Account> findByIdWithLock(UUID id) {
        return jpaAccountRepository.findWithLockById(id).map(OutboundAccountMapper::toDomain);
    }

    @Override
    public PageResult<Account> findByCustomerId(UUID customerId, int page, int size) {
        Page<JpaAccountEntity> result = jpaAccountRepository.findByCustomerId(
                customerId, PageRequest.of(page, size, NEWEST_FIRST)
        );

        List<Account> content = result.getContent()
                .stream()
                .map(OutboundAccountMapper::toDomain)
                .collect(Collectors.toList());

        return new PageResult<>(content, page, size, result.getTotalElements());
    }

    @Override
    public long countOpenByCustomerId(UUID customerId) {
        return jpaAccountRepository.countByCustomerIdAndDeletedAtIsNull(customerId);
    }

    @Override
    public List<UUID> findYieldEligibleIds(LocalDate yieldDate, UUID afterId, int limit) {
        LocalDateTime openedBefore = yieldDate.plusDays(1).atStartOfDay();
        if (afterId == null) {
            return jpaAccountRepository.findFirstYieldEligibleIds(openedBefore, PageRequest.of(0, limit));
        }
        return jpaAccountRepository.findYieldEligibleIdsAfter(openedBefore, afterId, PageRequest.of(0, limit));
    }

    @Override
    public long nextAccountNumber() {
        return jpaAccountRepository.nextAccountNumber();
    }

    @Override
    public boolean existsByIdAndCustomerId(UUID id, UUID customerId) {
        return jpaAccountRepository.existsByIdAndCustomerId(id, customerId);
    }
}
