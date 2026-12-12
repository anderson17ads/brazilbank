package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.MaxAccountsPerCustomerExceededException;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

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

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateAccountUseCase createAccountUseCase;

    @MockBean
    private ListAccountUseCase listAccountUseCase;

    @Test
    void shouldReturnCreatedWithLocationWhenAccountIsOpened() throws Exception {
        // given
        when(createAccountUseCase.execute(any(CreateAccountCommand.class))).thenReturn(persistedAccount());

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(validRequestBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/accounts/" + ACCOUNT_ID))
                .andExpect(jsonPath("$.id").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.customer_id").value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.type").value("CHECKING"))
                .andExpect(jsonPath("$.created_at").value("2025-09-30 01:07:05"));
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenRequiredFieldsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors", hasSize(3)));

        verify(createAccountUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenBalanceIsNotANumber() throws Exception {
        // given
        String body = String.format(
                "{\"balance\": \"abc\", \"customer_id\": \"%s\", \"type\": \"CHECKING\"}", CUSTOMER_ID
        );

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid value for field 'balance'. Expected type is numeric format (e.g., 100.50)."));
    }

    @Test
    void shouldReturnBadRequestWhenTypeIsNotAValidAccountType() throws Exception {
        // given
        String body = String.format(
                "{\"balance\": 500.00, \"customer_id\": \"%s\", \"type\": \"FOO\"}", CUSTOMER_ID
        );

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid value for field 'type'. Expected one of [CHECKING, SAVINGS, PAYROLL]."));

        verify(createAccountUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnNotFoundWhenCustomerDoesNotExist() throws Exception {
        // given
        when(createAccountUseCase.execute(any(CreateAccountCommand.class)))
                .thenThrow(new CustomerNotFoundException(CUSTOMER_ID));

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(validRequestBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(String.format("Customer %s not found", CUSTOMER_ID)));
    }

    @Test
    void shouldReturnUnprocessableEntityWhenCustomerReachedTheAccountLimit() throws Exception {
        // given
        when(createAccountUseCase.execute(any(CreateAccountCommand.class)))
                .thenThrow(new MaxAccountsPerCustomerExceededException(CUSTOMER_ID, 3, 3));

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(validRequestBody()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void shouldReturnAllAccountsWhenListing() throws Exception {
        // given
        when(listAccountUseCase.execute()).thenReturn(Collections.singletonList(persistedAccount()));

        // when / then
        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ACCOUNT_ID.toString()));
    }

    private static String validRequestBody() {
        return String.format(
                "{\"balance\": 500.00, \"customer_id\": \"%s\", \"type\": \"CHECKING\"}", CUSTOMER_ID
        );
    }

    private static Account persistedAccount() {
        return new Account(
                ACCOUNT_ID,
                "3332ba32-a",
                new BigDecimal("500.00"),
                CUSTOMER_ID,
                AccountType.CHECKING,
                LocalDateTime.of(2025, 9, 30, 1, 7, 5),
                null,
                null
        );
    }
}
