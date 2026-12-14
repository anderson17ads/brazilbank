package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.list.ListCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.notification.list.ListNotificationUseCase;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.command.customer.ListCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerAlreadyExistsException;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    private static final String VALID_CREATE_BODY = "{"
            + "\"name\": \"Maria Silva\", "
            + "\"email\": \"maria.silva@example.com\", "
            + "\"document\": \"52998224725\", "
            + "\"phone\": \"11987654321\", "
            + "\"birth_date\": \"1990-05-15\", "
            + "\"password\": \"my-password-123\""
            + "}";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateCustomerUseCase createCustomerUseCase;

    @MockBean
    private ListCustomerUseCase listCustomerUseCase;

    @MockBean
    private FindByIdCustomerUseCase findByIdCustomerUseCase;

    @MockBean
    private ListNotificationUseCase listNotificationUseCase;

    @Test
    void shouldReturnCustomerWhenIdExists() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        Customer customer = new Customer(
                id,
                "Maria Silva",
                Email.of("maria.silva@example.com"),
                Document.of("52998224725"),
                "11987654321",
                LocalDate.of(1990, 5, 15),
                LocalDateTime.of(2025, 9, 30, 1, 7, 5),
                null,
                null
        );
        when(findByIdCustomerUseCase.execute(id)).thenReturn(customer);

        // when / then
        mockMvc.perform(get("/customers/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Maria Silva"));
    }

    @Test
    void shouldReturnNotFoundWhenCustomerDoesNotExist() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        when(findByIdCustomerUseCase.execute(id)).thenThrow(new CustomerNotFoundException(id));

        // when / then
        mockMvc.perform(get("/customers/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(String.format("Customer %s not found", id)));
    }

    @Test
    void shouldReturnBadRequestWhenIdIsNotAValidUuid() throws Exception {
        // when / then
        mockMvc.perform(get("/customers/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Invalid value for parameter 'id'. "
                                + "Expected type is valid UUID format (xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx)."
                ));

        verify(findByIdCustomerUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnCreatedWithLocationWhenCustomerIsCreated() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        when(createCustomerUseCase.execute(any(CreateCustomerCommand.class))).thenReturn(new Customer(
                id, "Maria Silva", Email.of("maria.silva@example.com"), Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.of(2025, 9, 30, 1, 7, 5), null, null
        ));

        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/customers/" + id))
                .andExpect(jsonPath("$.birth_date").value("1990-05-15"))
                .andExpect(jsonPath("$.created_at").value("2025-09-30 01:07:05"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenRequiredFieldsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors", hasSize(6)));

        verify(createCustomerUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenBirthDateHasInvalidFormat() throws Exception {
        // given
        String body = VALID_CREATE_BODY.replace("1990-05-15", "15/05/1990");

        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid value for field 'birth_date'. Expected type is format yyyy-MM-dd."));
    }

    @Test
    void shouldReturnBadRequestWhenBodyIsMalformedJson() throws Exception {
        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request"));
    }

    @Test
    void shouldReturnUnprocessableEntityWhenEmailIsAlreadyRegistered() throws Exception {
        // given
        when(createCustomerUseCase.execute(any(CreateCustomerCommand.class)))
                .thenThrow(new CustomerAlreadyExistsException(Email.of("maria.silva@example.com")));

        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE_BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Customer maria.silva@example.com already exists"));
    }

    @Test
    void shouldReturnUnprocessableEntityWhenDomainRejectsTheCustomer() throws Exception {
        // given
        when(createCustomerUseCase.execute(any(CreateCustomerCommand.class)))
                .thenThrow(new InvalidCustomerException("Customer birth date cannot be in the future"));

        // when / then
        mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE_BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Customer birth date cannot be in the future"));
    }

    @Test
    void shouldReturnConflictWhenDatabaseRejectsTheDataAsDuplicate() throws Exception {
        // given
        when(createCustomerUseCase.execute(any(CreateCustomerCommand.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        // when / then
        mockMvc.perform(post("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CREATE_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The request conflicts with data that already exists."));
    }

    @Test
    void shouldReturnUnexpectedErrorWhenAnUnhandledExceptionOccurs() throws Exception {
        // given
        when(listCustomerUseCase.execute(any(ListCustomerCommand.class))).thenThrow(new RuntimeException("boom"));

        // when / then
        mockMvc.perform(get("/customers"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500));
    }

    @Test
    void shouldReturnPageOfCustomersWithDefaultPaginationWhenListing() throws Exception {
        // given
        when(listCustomerUseCase.execute(any(ListCustomerCommand.class))).thenReturn(new PageResult<>(
                Collections.singletonList(new Customer(
                        UUID.randomUUID(), "Maria Silva", Email.of("maria.silva@example.com"), Document.of("52998224725"), "11987654321",
                        LocalDate.of(1990, 5, 15), LocalDateTime.of(2025, 9, 30, 1, 7, 5), null, null
                )),
                0, 20, 1
        ));

        // when / then
        mockMvc.perform(get("/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("maria.silva@example.com"))
                .andExpect(jsonPath("$.total_pages").value(1));

        ArgumentCaptor<ListCustomerCommand> command = ArgumentCaptor.forClass(ListCustomerCommand.class);
        verify(listCustomerUseCase).execute(command.capture());
        assertThat(command.getValue().getPage()).isZero();
        assertThat(command.getValue().getSize()).isEqualTo(20);
    }

    @Test
    void shouldReturnPageOfNotificationsWhenCustomerExists() throws Exception {
        // given
        UUID customerId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();
        when(listNotificationUseCase.execute(any(ListNotificationCommand.class))).thenReturn(new PageResult<>(
                Collections.singletonList(new Notification(
                        UUID.randomUUID(), customerId, transferId, NotificationType.TRANSFER_RECEIVED,
                        "You received R$ 25.00 from account 0000000001-8", LocalDateTime.of(2025, 9, 30, 1, 7, 5)
                )),
                1, 5, 6
        ));

        // when / then
        mockMvc.perform(get("/customers/{id}/notifications", customerId).param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].customer_id").value(customerId.toString()))
                .andExpect(jsonPath("$.content[0].type").value("TRANSFER_RECEIVED"))
                .andExpect(jsonPath("$.content[0].message").value("You received R$ 25.00 from account 0000000001-8"))
                .andExpect(jsonPath("$.content[0].transfer_id").value(transferId.toString()))
                .andExpect(jsonPath("$.content[0].created_at").value("2025-09-30 01:07:05"))
                .andExpect(jsonPath("$.total_pages").value(2));

        ArgumentCaptor<ListNotificationCommand> command = ArgumentCaptor.forClass(ListNotificationCommand.class);
        verify(listNotificationUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(customerId);
        assertThat(command.getValue().getPage()).isEqualTo(1);
        assertThat(command.getValue().getSize()).isEqualTo(5);
    }

    @Test
    void shouldReturnNotFoundWhenListingNotificationsOfUnknownCustomer() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        when(listNotificationUseCase.execute(any(ListNotificationCommand.class)))
                .thenThrow(new CustomerNotFoundException(id));

        // when / then
        mockMvc.perform(get("/customers/{id}/notifications", id)).andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnBadRequestWhenNotificationPageSizeIsAboveTheLimit() throws Exception {
        // when / then
        mockMvc.perform(get("/customers/{id}/notifications", UUID.randomUUID()).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));

        verify(listNotificationUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenCustomerPageIsNegative() throws Exception {
        // when / then
        mockMvc.perform(get("/customers").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"))
                .andExpect(jsonPath("$.errors[0].message").value("Page must be zero or greater"));

        verify(listCustomerUseCase, never()).execute(any());
    }
}
