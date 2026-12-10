package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.list.ListCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateCustomerUseCase createCustomerUseCase;

    @MockBean
    private ListCustomerUseCase listCustomerUseCase;

    @MockBean
    private FindByIdCustomerUseCase findByIdCustomerUseCase;

    @Test
    void shouldReturnCustomerWhenIdExists() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        Customer customer = new Customer(
                id,
                "Maria Silva",
                "maria.silva@example.com",
                "654321",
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
}
