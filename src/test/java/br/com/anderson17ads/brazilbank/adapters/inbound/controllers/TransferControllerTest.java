package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.command.transfer.FindByIdTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.findById.FindByIdTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.InvalidTransferException;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(LoggedInCustomer.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(TransferController.class)
class TransferControllerTest {

    private static final UUID SOURCE_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();
    private static final UUID KEY = UUID.randomUUID();
    private static final String VALID_BODY = String.format(
            "{\"source_account_id\": \"%s\", \"target_account_id\": \"%s\", \"amount\": 25.00}", SOURCE_ID, TARGET_ID
    );

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateTransferUseCase createTransferUseCase;

    @MockitoBean
    private FindByIdTransferUseCase findByIdTransferUseCase;

    @Test
    void shouldReturnCreatedWithTransferWhenTransferSucceeds() throws Exception {
        // given
        UUID transferId = UUID.randomUUID();
        when(createTransferUseCase.execute(any(CreateTransferCommand.class))).thenReturn(new Transfer(
                transferId, SOURCE_ID, TARGET_ID, Money.of("25.00"), KEY, LocalDateTime.of(2025, 9, 30, 1, 7, 5)
        ));

        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/transfers/" + transferId))
                .andExpect(jsonPath("$.id").value(transferId.toString()))
                .andExpect(jsonPath("$.source_account_id").value(SOURCE_ID.toString()))
                .andExpect(jsonPath("$.target_account_id").value(TARGET_ID.toString()))
                .andExpect(jsonPath("$.amount").value(25.00))
                .andExpect(jsonPath("$.created_at").value("2025-09-30 01:07:05"));

        ArgumentCaptor<CreateTransferCommand> command = ArgumentCaptor.forClass(CreateTransferCommand.class);
        verify(createTransferUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(LoggedInCustomer.ID);
        assertThat(command.getValue().getSourceAccountId()).isEqualTo(SOURCE_ID);
        assertThat(command.getValue().getTargetAccountId()).isEqualTo(TARGET_ID);
        assertThat(command.getValue().getAmount()).isEqualByComparingTo("25.00");
        assertThat(command.getValue().getIdempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenRequiredFieldsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", KEY).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(
                        containsInAnyOrder("sourceAccountId", "targetAccountId", "amount")
                ));

        verify(createTransferUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenIdempotencyKeyIsMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Header 'Idempotency-Key' is required."));

        verify(createTransferUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnBadRequestWhenIdempotencyKeyIsNotAUuid() throws Exception {
        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", "abc")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(startsWith("Invalid value for parameter 'Idempotency-Key'")));

        verify(createTransferUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnUnprocessableEntityWhenSourceBalanceIsInsufficient() throws Exception {
        // given
        when(createTransferUseCase.execute(any(CreateTransferCommand.class)))
                .thenThrow(new InsufficientBalanceException(SOURCE_ID, Money.of("10.00"), Money.of("25.00")));

        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void shouldReturnUnprocessableEntityWhenTransferringToTheSameAccount() throws Exception {
        // given
        when(createTransferUseCase.execute(any(CreateTransferCommand.class)))
                .thenThrow(new InvalidTransferException("Source and target accounts must be different"));

        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Source and target accounts must be different"));
    }

    @Test
    void shouldReturnNotFoundWhenAnAccountDoesNotExist() throws Exception {
        // given
        when(createTransferUseCase.execute(any(CreateTransferCommand.class)))
                .thenThrow(new AccountNotFoundException(TARGET_ID));

        // when / then
        mockMvc.perform(post("/transfers").header("Idempotency-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnTransferWhenIdExists() throws Exception {
        // given
        UUID transferId = UUID.randomUUID();
        when(findByIdTransferUseCase.execute(any(FindByIdTransferCommand.class))).thenReturn(new Transfer(
                transferId, SOURCE_ID, TARGET_ID, Money.of("25.00"), KEY, LocalDateTime.of(2025, 9, 30, 1, 7, 5)
        ));

        // when / then
        mockMvc.perform(get("/transfers/{id}", transferId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transferId.toString()))
                .andExpect(jsonPath("$.source_account_id").value(SOURCE_ID.toString()));

        ArgumentCaptor<FindByIdTransferCommand> command = ArgumentCaptor.forClass(FindByIdTransferCommand.class);
        verify(findByIdTransferUseCase).execute(command.capture());
        assertThat(command.getValue().getCustomerId()).isEqualTo(LoggedInCustomer.ID);
        assertThat(command.getValue().getTransferId()).isEqualTo(transferId);
    }

    @Test
    void shouldReturnNotFoundWhenTransferDoesNotExist() throws Exception {
        // given
        UUID transferId = UUID.randomUUID();
        when(findByIdTransferUseCase.execute(any(FindByIdTransferCommand.class))).thenThrow(new TransferNotFoundException(transferId));

        // when / then
        mockMvc.perform(get("/transfers/{id}", transferId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(String.format("Transfer %s not found", transferId)));
    }
}
