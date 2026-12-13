package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundAccountMapper;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaAccountRepositoryAdapter implements AccountRepository {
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
        return jpaAccountRepository.findById(id)
                .map(OutboundAccountMapper::toDomain);
    }

    @Override
    public Optional<Account> findByIdWithLock(UUID id) {
        return jpaAccountRepository.findWithLockById(id).map(OutboundAccountMapper::toDomain);
    }

    @Override
    public List<Account> findAll() {
        return jpaAccountRepository
                .findAll()
                .stream()
                .map(OutboundAccountMapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countByCustomerId(UUID customerId) {
        return jpaAccountRepository.countByCustomerId(customerId);
    }

    @Override
    public long nextAccountNumber() {
        return jpaAccountRepository.nextAccountNumber();
    }
}
