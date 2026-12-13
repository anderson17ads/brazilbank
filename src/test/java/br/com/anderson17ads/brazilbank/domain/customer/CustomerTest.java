package br.com.anderson17ads.brazilbank.domain.customer;

import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerTest {

    private static final String NAME = "Maria Silva";
    private static final String EMAIL = "maria.silva@example.com";
    private static final String DOCUMENT = "654321";
    private static final String PHONE = "11987654321";
    private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 5, 15);

    @Test
    void shouldCreateCustomerWhenAllFieldsAreValid() {
        // when
        Customer customer = new Customer(NAME, EMAIL, DOCUMENT, PHONE, BIRTH_DATE);

        // then
        assertThat(customer.getName()).isEqualTo(NAME);
        assertThat(customer.getEmail()).isEqualTo(EMAIL);
        assertThat(customer.getBirthDate()).isEqualTo(BIRTH_DATE);
        assertThat(customer.getCreatedAt()).isNotNull();
        assertThat(customer.getUpdatedAt()).isNull();
        assertThat(customer.getDeletedAt()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldThrowExceptionWhenNameIsBlank(String name) {
        assertThatThrownBy(() -> new Customer(name, EMAIL, DOCUMENT, PHONE, BIRTH_DATE))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer name is required");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldThrowExceptionWhenEmailIsBlank(String email) {
        assertThatThrownBy(() -> new Customer(NAME, email, DOCUMENT, PHONE, BIRTH_DATE))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer email is required");
    }

    @Test
    void shouldThrowExceptionWhenDocumentIsMissing() {
        assertThatThrownBy(() -> new Customer(NAME, EMAIL, null, PHONE, BIRTH_DATE))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer document is required");
    }

    @Test
    void shouldThrowExceptionWhenPhoneIsMissing() {
        assertThatThrownBy(() -> new Customer(NAME, EMAIL, DOCUMENT, null, BIRTH_DATE))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer phone is required");
    }

    @Test
    void shouldThrowExceptionWhenBirthDateIsMissing() {
        assertThatThrownBy(() -> new Customer(NAME, EMAIL, DOCUMENT, PHONE, null))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer birth date is required");
    }

    @Test
    void shouldThrowExceptionWhenBirthDateIsInTheFuture() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        assertThatThrownBy(() -> new Customer(NAME, EMAIL, DOCUMENT, PHONE, tomorrow))
                .isInstanceOf(InvalidCustomerException.class)
                .hasMessage("Customer birth date cannot be in the future");
    }

    @Test
    void shouldAcceptBirthDateWhenItIsToday() {
        Customer customer = new Customer(NAME, EMAIL, DOCUMENT, PHONE, LocalDate.now());

        assertThat(customer.getBirthDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void shouldNotValidateWhenRebuildingPersistedCustomer() {
        Customer customer = new Customer(null, null, null, null, null, null, null, null, null);

        assertThat(customer.getName()).isNull();
    }
}
