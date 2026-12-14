package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import br.com.anderson17ads.brazilbank.adapters.outbound.mapper.OutboundCustomerMapper;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class JpaCustomerRepositoryAdapter implements CustomerRepository {
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    static final String EMAIL_UNIQUE_CONSTRAINT = "customers_email_unique";
    static final String DOCUMENT_UNIQUE_CONSTRAINT = "customers_document_unique";

    private final JpaCustomerRepository jpaCustomerRepository;

    public JpaCustomerRepositoryAdapter(JpaCustomerRepository jpaCustomerRepository) {
        this.jpaCustomerRepository = jpaCustomerRepository;
    }

    /**
     * Flushes so that the database refuses a duplicate here, where it can be translated. Inside a unit of work,
     * a plain save would only send the INSERT at the end, out of reach of this catch.
     */
    @Override
    public Customer save(Customer customer) {
        try {
            JpaCustomerEntity saved = jpaCustomerRepository.saveAndFlush(new JpaCustomerEntity(customer));
            return OutboundCustomerMapper.toDomain(saved);
        } catch (DataIntegrityViolationException e) {
            if (violates(e, EMAIL_UNIQUE_CONSTRAINT)) {
                throw new CustomerAlreadyExistsException(customer.getEmail());
            }
            if (violates(e, DOCUMENT_UNIQUE_CONSTRAINT)) {
                throw new CustomerAlreadyExistsException(customer.getDocument());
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
    public Optional<Customer> findByEmail(Email email) {
        return jpaCustomerRepository.findByEmail(email.getValue()).map(OutboundCustomerMapper::toDomain);
    }

    @Override
    public boolean existsById(UUID id) {
        return jpaCustomerRepository.existsById(id);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return jpaCustomerRepository.existsByEmail(email.getValue());
    }

    @Override
    public boolean existsByDocument(Document document) {
        return jpaCustomerRepository.existsByDocument(document.getValue());
    }

    @Override
    public PageResult<Customer> findAll(int page, int size) {
        Page<JpaCustomerEntity> result = jpaCustomerRepository.findAll(PageRequest.of(page, size, NEWEST_FIRST));

        List<Customer> content = result.getContent()
                .stream()
                .map(OutboundCustomerMapper::toDomain)
                .collect(Collectors.toList());

        return new PageResult<>(content, page, size, result.getTotalElements());
    }

    @Override
    public void lockById(UUID id) {
        jpaCustomerRepository.findWithLockById(id);
    }
}
