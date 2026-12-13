package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.customer;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaCustomerEntity;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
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

@ExtendWith(MockitoExtension.class)
class JpaCustomerRepositoryAdapterTest {

    private static final String EMAIL = "maria.silva@example.com";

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
        when(jpaCustomerRepository.save(any(JpaCustomerEntity.class))).thenAnswer(invocation -> {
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
        when(jpaCustomerRepository.save(any(JpaCustomerEntity.class)))
                .thenThrow(violationOf(JpaCustomerRepositoryAdapter.EMAIL_UNIQUE_CONSTRAINT));

        // when / then
        assertThatThrownBy(() -> adapter.save(newCustomer()))
                .isInstanceOf(CustomerAlreadyExistsException.class)
                .hasMessage("Customer " + EMAIL + " already exists");
    }

    @Test
    void shouldRethrowOriginalExceptionWhenAnotherConstraintIsViolated() {
        // given
        DataIntegrityViolationException otherViolation = violationOf("some_other_constraint");
        when(jpaCustomerRepository.save(any(JpaCustomerEntity.class))).thenThrow(otherViolation);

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
        return new Customer("Maria Silva", EMAIL, "654321", "11987654321", LocalDate.of(1990, 5, 15));
    }
}
