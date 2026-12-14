package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import java.util.Collections;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JpaCustomerRepositoryAdapterTest {

    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final Document DOCUMENT = Document.of("52998224725");

    @Mock
    private JpaCustomerRepository jpaCustomerRepository;

    private JpaCustomerRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaCustomerRepositoryAdapter(jpaCustomerRepository);
    }

    @Test
    void shouldReturnSavedCustomerWithGeneratedIdWhenSaving() {
        // given
        UUID generatedId = UUID.randomUUID();
        when(jpaCustomerRepository.saveAndFlush(any(JpaCustomerEntity.class))).thenAnswer(invocation -> {
            JpaCustomerEntity entity = invocation.getArgument(0);
            entity.setId(generatedId);
            return entity;
        });

        // when
        Customer saved = adapter.save(newCustomer());

        // then
        assertThat(saved.getId()).isEqualTo(generatedId);
        assertThat(saved.getEmail()).isEqualTo(EMAIL);
    }

    @Test
    void shouldThrowCustomerAlreadyExistsWhenDatabaseRejectsDuplicateEmail() {
        // given
        when(jpaCustomerRepository.saveAndFlush(any(JpaCustomerEntity.class)))
                .thenThrow(violationOf(JpaCustomerRepositoryAdapter.EMAIL_UNIQUE_CONSTRAINT));

        // when / then
        assertThatThrownBy(() -> adapter.save(newCustomer()))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer " + EMAIL + " already exists");
    }

    @Test
    void shouldThrowCustomerAlreadyExistsWhenDatabaseRejectsDuplicateDocument() {
        // given
        when(jpaCustomerRepository.saveAndFlush(any(JpaCustomerEntity.class)))
                .thenThrow(violationOf(JpaCustomerRepositoryAdapter.DOCUMENT_UNIQUE_CONSTRAINT));

        // when / then
        assertThatThrownBy(() -> adapter.save(newCustomer()))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer with document ***.982.247-** already exists");
    }

    @Test
    void shouldRethrowOriginalExceptionWhenAnotherConstraintIsViolated() {
        // given
        DataIntegrityViolationException otherViolation = violationOf("some_other_constraint");
        when(jpaCustomerRepository.saveAndFlush(any(JpaCustomerEntity.class))).thenThrow(otherViolation);

        // when / then
        assertThatThrownBy(() -> adapter.save(newCustomer())).isSameAs(otherViolation);
    }

    private static DataIntegrityViolationException violationOf(String constraintName) {
        return new DataIntegrityViolationException(
                "could not execute statement",
                new ConstraintViolationException("duplicate key", new SQLException("duplicate key"), constraintName)
        );
    }

    private static Customer newCustomer() {
        return new Customer("Maria Silva", EMAIL, DOCUMENT, "11987654321", LocalDate.of(1990, 5, 15));
    }

    @Test
    void shouldRequestNewestFirstWithIdAsTieBreakerWhenListingAll() {
        // given
        JpaCustomerEntity entity = new JpaCustomerEntity();
        entity.setId(UUID.randomUUID());
        entity.setEmail(EMAIL.getValue());
        entity.setDocument(DOCUMENT.getValue());
        when(jpaCustomerRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(entity), PageRequest.of(0, 2), 3));

        // when
        PageResult<Customer> result = adapter.findAll(0, 2);

        // then
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(jpaCustomerRepository).findAll(pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        assertThat(result.getContent()).extracting(Customer::getId).containsExactly(entity.getId());
        assertThat(result.getTotalPages()).isEqualTo(2);
    }
}
