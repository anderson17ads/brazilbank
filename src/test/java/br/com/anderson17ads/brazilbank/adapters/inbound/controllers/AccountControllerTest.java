package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.PageCursorCodec;
import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.MaxAccountsPerCustomerExceededException;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.shared.exception.InvalidAmountException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import br.com.anderson17ads.brazilbank.domain.transaction.exception.TransactionNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(LoggedInCustomer.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(AccountController.class)
class AccountControllerTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID KEY = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = LoggedInCustomer.ID;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateAccountUseCase createAccountUseCase;

    @MockitoBean
    private ListAccountUseCase listAccountUseCase;

    @MockitoBean
    private DepositAccountUseCase depositAccountUseCase;

    @MockitoBean
    private WithdrawAccountUseCase withdrawAccountUseCase;

    @MockitoBean
    private ListTransactionUseCase listTransactionUseCase;

    @MockitoBean
    private FindByIdTransactionUseCase findByIdTransactionUseCase;

    @MockitoBean
    private CloseAccountUseCase closeAccountUseCase;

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

        ArgumentCaptor<CreateAccountCommand> command = ArgumentCaptor.forClass(CreateAccountCommand.class);
        verify(createAccountUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenRequiredFieldsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors", hasSize(2)));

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
        String body = "{\"balance\": 500.00, \"type\": \"FOO\"}";

        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid value for field 'type'. Expected one of [CHECKING, SAVINGS, PAYROLL]."));

        verify(createAccountUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnMethodNotAllowedWithAllowedMethodsWhenMethodIsNotSupported() throws Exception {
        // when / then
        mockMvc.perform(put("/accounts").contentType(MediaType.APPLICATION_JSON).content(validRequestBody()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("POST")))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.message").value("Method PUT is not supported by this endpoint."));
    }

    @Test
    void shouldReturnUnsupportedMediaTypeWhenBodyIsNotJson() throws Exception {
        // when / then
        mockMvc.perform(post("/accounts").contentType(MediaType.TEXT_PLAIN).content(validRequestBody()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.message")
                        .value("Content-Type 'text/plain' is not supported. Use 'application/json'."));

        verifyNoInteractions(createAccountUseCase);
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
    void shouldReturnPageOfAccountsWhenListing() throws Exception {
        // given
        when(listAccountUseCase.execute(any(ListAccountCommand.class)))
                .thenReturn(new PageResult<>(Collections.singletonList(persistedAccount()), 1, 5, 6));

        // when / then
        mockMvc.perform(get("/accounts").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.total_elements").value(6))
                .andExpect(jsonPath("$.total_pages").value(2));

        ArgumentCaptor<ListAccountCommand> command = ArgumentCaptor.forClass(ListAccountCommand.class);
        verify(listAccountUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getPage()).isEqualTo(1);
        assertThat(command.getValue().getSize()).isEqualTo(5);
    }

    @Test
    void shouldReturnBadRequestWhenAccountPageSizeIsAboveTheMaximum() throws Exception {
        // when / then
        mockMvc.perform(get("/accounts").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));

        verify(listAccountUseCase, never()).execute(any());
    }

    private static String validRequestBody() {
        return "{\"balance\": 500.00, \"type\": \"CHECKING\"}";
    }

    private static Account persistedAccount() {
        return new Account(
                ACCOUNT_ID,
                AccountNumber.restore("3332ba32-a"),
                Money.of("500.00"),
                CUSTOMER_ID,
                AccountType.CHECKING,
                LocalDateTime.of(2025, 9, 30, 1, 7, 5),
                null,
                null,
                0L
        );
    }

    @Test
    void shouldReturnCreatedWithTransactionWhenDepositSucceeds() throws Exception {
        // given
        UUID transactionId = UUID.randomUUID();
        when(depositAccountUseCase.execute(any(DepositAccountCommand.class))).thenReturn(new Transaction(
                transactionId, ACCOUNT_ID, TransactionType.DEPOSIT, Money.of("50.00"),
                Money.of("550.00"), LocalDateTime.of(2025, 9, 30, 1, 7, 5), null, KEY, null
        ));

        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 50.00}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/accounts/" + ACCOUNT_ID + "/transactions/" + transactionId))
                .andExpect(jsonPath("$.id").value(transactionId.toString()))
                .andExpect(jsonPath("$.account_id").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.balance_after").value(550.00))
                .andExpect(jsonPath("$.created_at").value("2025-09-30 01:07:05"));

        ArgumentCaptor<DepositAccountCommand> command = ArgumentCaptor.forClass(DepositAccountCommand.class);
        verify(depositAccountUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(command.getValue().getIdempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldReturnBadRequestWhenDepositAmountIsMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("amount"));

        verify(depositAccountUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnNotFoundWhenDepositingIntoUnknownAccount() throws Exception {
        // given
        when(depositAccountUseCase.execute(any(DepositAccountCommand.class)))
                .thenThrow(new AccountNotFoundException(ACCOUNT_ID));

        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 50.00}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(String.format("Account %s not found", ACCOUNT_ID)));
    }

    @Test
    void shouldReturnUnprocessableEntityWhenDepositAmountIsInvalid() throws Exception {
        // given
        when(depositAccountUseCase.execute(any(DepositAccountCommand.class)))
                .thenThrow(new InvalidAmountException("Deposit amount must be greater than zero"));

        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": -1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Deposit amount must be greater than zero"));
    }

    @Test
    void shouldReturnConflictWhenAccountWasModifiedConcurrently() throws Exception {
        // given
        when(depositAccountUseCase.execute(any(DepositAccountCommand.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException("JpaAccountEntity", ACCOUNT_ID));

        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 50.00}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("The resource was modified by another operation. Please retry."));
    }

    @Test
    void shouldReturnCreatedWithTransactionWhenWithdrawalSucceeds() throws Exception {
        // given
        UUID transactionId = UUID.randomUUID();
        when(withdrawAccountUseCase.execute(any(WithdrawAccountCommand.class))).thenReturn(new Transaction(
                transactionId, ACCOUNT_ID, TransactionType.WITHDRAWAL, Money.of("30.00"),
                Money.of("470.00"), LocalDateTime.of(2025, 9, 30, 1, 7, 5), null, KEY, null
        ));

        // when / then
        mockMvc.perform(post("/accounts/{id}/withdrawals", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 30.00}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/accounts/" + ACCOUNT_ID + "/transactions/" + transactionId))
                .andExpect(jsonPath("$.id").value(transactionId.toString()))
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.amount").value(30.00))
                .andExpect(jsonPath("$.balance_after").value(470.00));

        ArgumentCaptor<WithdrawAccountCommand> command = ArgumentCaptor.forClass(WithdrawAccountCommand.class);
        verify(withdrawAccountUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(command.getValue().getIdempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldReturnBadRequestWhenWithdrawalAmountIsMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/accounts/{id}/withdrawals", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("amount"));

        verify(withdrawAccountUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnUnprocessableEntityWhenBalanceIsInsufficient() throws Exception {
        // given
        when(withdrawAccountUseCase.execute(any(WithdrawAccountCommand.class)))
                .thenThrow(new InsufficientBalanceException(ACCOUNT_ID, Money.of("100.00"), Money.of("150.00")));

        // when / then
        mockMvc.perform(post("/accounts/{id}/withdrawals", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 150.00}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(String.format(
                        "Insufficient balance in account %s: requested 150.00, available 100.00", ACCOUNT_ID
                )));
    }

    @Test
    void shouldReturnNotFoundWhenWithdrawingFromUnknownAccount() throws Exception {
        // given
        when(withdrawAccountUseCase.execute(any(WithdrawAccountCommand.class)))
                .thenThrow(new AccountNotFoundException(ACCOUNT_ID));

        // when / then
        mockMvc.perform(post("/accounts/{id}/withdrawals", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 30.00}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnConflictWhenWithdrawalHitsConcurrentChange() throws Exception {
        // given
        when(withdrawAccountUseCase.execute(any(WithdrawAccountCommand.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException("JpaAccountEntity", ACCOUNT_ID));

        // when / then
        mockMvc.perform(post("/accounts/{id}/withdrawals", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 30.00}"))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturnTheFirstStatementPageWithTheCursorOfTheNextWhenNoParamsAreGiven() throws Exception {
        // given
        Transaction newest = new Transaction(
                UUID.randomUUID(), ACCOUNT_ID, TransactionType.WITHDRAWAL, Money.of("30.00"),
                Money.of("520.00"), LocalDateTime.of(2025, 9, 30, 2, 0, 0), null, KEY, null
        );
        Transaction oldest = new Transaction(
                UUID.randomUUID(), ACCOUNT_ID, TransactionType.DEPOSIT, Money.of("50.00"),
                Money.of("550.00"), LocalDateTime.of(2025, 9, 30, 1, 0, 0), null, KEY, null
        );
        when(listTransactionUseCase.execute(any(ListTransactionCommand.class)))
                .thenReturn(new CursorPage<>(Arrays.asList(newest, oldest), true));

        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions", ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.content[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.next_cursor").value(PageCursorCodec.encode(PageCursor.of(oldest.getCreatedAt(), oldest.getId()))))
                .andExpect(jsonPath("$.page").doesNotExist())
                .andExpect(jsonPath("$.total_elements").doesNotExist());

        ArgumentCaptor<ListTransactionCommand> command = ArgumentCaptor.forClass(ListTransactionCommand.class);
        verify(listTransactionUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(command.getValue().getAfter()).isEmpty();
        assertThat(command.getValue().getSize()).isEqualTo(20);
    }

    @Test
    void shouldReadAfterTheCursorWhenOneIsGiven() throws Exception {
        // given
        PageCursor cursor = PageCursor.of(LocalDateTime.of(2025, 9, 30, 1, 0, 0, 123456000), UUID.randomUUID());
        when(listTransactionUseCase.execute(any(ListTransactionCommand.class)))
                .thenReturn(new CursorPage<>(Collections.<Transaction>emptyList(), false));

        // when / then: the last page has no next cursor
        mockMvc.perform(get("/accounts/{id}/transactions", ACCOUNT_ID)
                        .param("cursor", PageCursorCodec.encode(cursor)).param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.next_cursor").value(nullValue()));

        ArgumentCaptor<ListTransactionCommand> command = ArgumentCaptor.forClass(ListTransactionCommand.class);
        verify(listTransactionUseCase).execute(command.capture());
        assertThat(command.getValue().getAfter()).contains(cursor);
        assertThat(command.getValue().getSize()).isEqualTo(50);
    }

    @Test
    void shouldReturnBadRequestWhenTheCursorWasNotMadeByTheApi() throws Exception {
        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions", ACCOUNT_ID).param("cursor", "made-up"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Invalid cursor: send back the next_cursor of the previous page, unchanged."));

        verify(listTransactionUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenPageSizeIsAboveTheMaximum() throws Exception {
        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions", ACCOUNT_ID).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value("Size must be at most 100"));

        verify(listTransactionUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnNotFoundWhenListingTransactionsOfUnknownAccount() throws Exception {
        // given
        when(listTransactionUseCase.execute(any(ListTransactionCommand.class)))
                .thenThrow(new AccountNotFoundException(ACCOUNT_ID));

        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions", ACCOUNT_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnTransactionWhenItBelongsToTheAccount() throws Exception {
        // given
        UUID transactionId = UUID.randomUUID();
        when(findByIdTransactionUseCase.execute(any(FindByIdTransactionCommand.class))).thenReturn(new Transaction(
                transactionId, ACCOUNT_ID, TransactionType.DEPOSIT, Money.of("50.00"),
                Money.of("550.00"), LocalDateTime.of(2025, 9, 30, 1, 7, 5), null, KEY, null
        ));

        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions/{transactionId}", ACCOUNT_ID, transactionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transactionId.toString()))
                .andExpect(jsonPath("$.type").value("DEPOSIT"));

        ArgumentCaptor<FindByIdTransactionCommand> command = ArgumentCaptor.forClass(FindByIdTransactionCommand.class);
        verify(findByIdTransactionUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(command.getValue().getTransactionId()).isEqualTo(transactionId);
    }

    @Test
    void shouldReturnNotFoundWhenTransactionIsNotInTheAccount() throws Exception {
        // given
        UUID transactionId = UUID.randomUUID();
        when(findByIdTransactionUseCase.execute(any(FindByIdTransactionCommand.class)))
                .thenThrow(new TransactionNotFoundException(ACCOUNT_ID, transactionId));

        // when / then
        mockMvc.perform(get("/accounts/{id}/transactions/{transactionId}", ACCOUNT_ID, transactionId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnNoContentWhenAccountIsClosed() throws Exception {
        // when / then
        mockMvc.perform(delete("/accounts/{id}", ACCOUNT_ID))
                .andExpect(status().isNoContent());

        ArgumentCaptor<CloseAccountCommand> command = ArgumentCaptor.forClass(CloseAccountCommand.class);
        verify(closeAccountUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(command.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
    }

    @Test
    void shouldReturnUnprocessableEntityWhenClosingAccountWithBalance() throws Exception {
        // given
        doThrow(new AccountHasBalanceException(ACCOUNT_ID, Money.of("10.00")))
                .when(closeAccountUseCase).execute(any(CloseAccountCommand.class));

        // when / then
        mockMvc.perform(delete("/accounts/{id}", ACCOUNT_ID))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(String.format(
                        "Account %s cannot be closed with balance 10.00: withdraw or transfer it first", ACCOUNT_ID
                )));
    }

    @Test
    void shouldReturnUnprocessableEntityWhenDepositingIntoClosedAccount() throws Exception {
        // given
        when(depositAccountUseCase.execute(any(DepositAccountCommand.class)))
                .thenThrow(new AccountClosedException(ACCOUNT_ID));

        // when / then
        mockMvc.perform(post("/accounts/{id}/deposits", ACCOUNT_ID).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 10.00}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(String.format("Account %s is closed", ACCOUNT_ID)));
    }

    @Test
    void shouldReturnNotFoundWhenClosingUnknownAccount() throws Exception {
        // given
        doThrow(new AccountNotFoundException(ACCOUNT_ID)).when(closeAccountUseCase).execute(any(CloseAccountCommand.class));

        // when / then
        mockMvc.perform(delete("/accounts/{id}", ACCOUNT_ID))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"deposits", "withdrawals"})
    void shouldReturnBadRequestWhenIdempotencyKeyIsMissing(String operation) throws Exception {
        // when / then
        mockMvc.perform(post("/accounts/{id}/" + operation, ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 10.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Header 'Idempotency-Key' is required."));

        verifyNoInteractions(depositAccountUseCase, withdrawAccountUseCase);
    }
}
