package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundCustomerMapper;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaCustomerRepositoryAdapter implements CustomerRepository {
    static final String EMAIL_UNIQUE_CONSTRAINT = "customers_email_unique";

    private final JpaCustomerRepository jpaCustomerRepository;

    public JpaCustomerRepositoryAdapter(JpaCustomerRepository jpaCustomerRepository) {
        this.jpaCustomerRepository = jpaCustomerRepository;
    }

    @Override
    public Customer save(Customer customer) {
        try {
            JpaCustomerEntity saved = jpaCustomerRepository.save(new JpaCustomerEntity(customer));
            return OutboundCustomerMapper.toDomain(saved);
        } catch (DataIntegrityViolationException e) {
            if (violates(e, EMAIL_UNIQUE_CONSTRAINT)) {
                throw new CustomerAlreadyExistsException(customer.getEmail());
            }
            throw e;
        }
    }

    private static boolean violates(DataIntegrityViolationException e, String constraintName) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException) {
                return constraintName.equals(((ConstraintViolationException) cause).getConstraintName());
            }
        }
        return false;
    }

    @Override
    public Optional<Customer> findById(UUID id) {
        Optional<JpaCustomerEntity> jpaCustomerEntity = jpaCustomerRepository.findById(id);
        return jpaCustomerEntity.map(OutboundCustomerMapper::toDomain);
    }

    @Override
    public Optional<Customer> findByEmail(String email) {
        Optional<JpaCustomerEntity> jpaCustomerEntity = jpaCustomerRepository.findByEmail(email);

        if (jpaCustomerEntity.isPresent()) {
            return jpaCustomerEntity.map(OutboundCustomerMapper::toDomain);
        }

        return Optional.empty();
    }

    @Override
    public boolean existsById(UUID id) {
        return jpaCustomerRepository.existsById(id);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpaCustomerRepository.existsByEmail(email);
    }

    @Override
    public List<Customer> findAll() {
        return jpaCustomerRepository
                .findAll()
                .stream()
                .map(OutboundCustomerMapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        jpaCustomerRepository.deleteById(id);
    }
}
