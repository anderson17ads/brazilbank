package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.ListSessionsCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.endSession.EndSessionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions.ListSessionsUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.credential.exception.SessionNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(LoggedInCustomer.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(SessionController.class)
class SessionControllerTest {

    private static final LocalDateTime LOGIN = LocalDateTime.of(2026, 12, 20, 9, 30);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListSessionsUseCase listSessionsUseCase;

    @MockitoBean
    private EndSessionUseCase endSessionUseCase;

    @Test
    void shouldListTheSessionsOfTheLoggedInCustomerMarkingTheOneOfThisRequest() throws Exception {
        // given
        UUID other = UUID.randomUUID();
        ActiveSession current = new ActiveSession(LoggedInCustomer.SESSION_ID, LOGIN, LOGIN.plusHours(2),
                LOGIN.plusDays(7), "Mozilla/5.0 (iPhone)");
        ActiveSession older = new ActiveSession(other, LOGIN.minusDays(1), LOGIN, LOGIN.plusDays(6), null);
        when(listSessionsUseCase.execute(new ListSessionsCommand(LoggedInCustomer.ID, 0, 20)))
                .thenReturn(new PageResult<>(List.of(current, older), 0, 20, 2));

        // when / then
        mockMvc.perform(get("/auth/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_elements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(LoggedInCustomer.SESSION_ID.toString()))
                .andExpect(jsonPath("$.content[0].device").value("Mozilla/5.0 (iPhone)"))
                .andExpect(jsonPath("$.content[0].started_at").value("2026-12-20 09:30:00"))
                .andExpect(jsonPath("$.content[0].last_used_at").value("2026-12-20 11:30:00"))
                .andExpect(jsonPath("$.content[0].expires_at").value("2026-12-27 09:30:00"))
                .andExpect(jsonPath("$.content[0].current").value(true))
                .andExpect(jsonPath("$.content[1].id").value(other.toString()))
                .andExpect(jsonPath("$.content[1].device").isEmpty())
                .andExpect(jsonPath("$.content[1].current").value(false));
    }

    @Test
    void shouldRefuseAPageLargerThanTheLimit() throws Exception {
        // when / then
        mockMvc.perform(get("/auth/sessions").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldEndASessionOfTheLoggedInCustomer() throws Exception {
        // given
        UUID session = UUID.randomUUID();

        // when / then
        mockMvc.perform(delete("/auth/sessions/{id}", session))
                .andExpect(status().isNoContent());
        verify(endSessionUseCase).execute(new EndSessionCommand(LoggedInCustomer.ID, session));
    }

    @Test
    void shouldAnswerNotFoundWhenTheSessionIsNotAnOpenOneOfTheCustomer() throws Exception {
        // given
        UUID session = UUID.randomUUID();
        doThrow(new SessionNotFoundException(session))
                .when(endSessionUseCase).execute(new EndSessionCommand(LoggedInCustomer.ID, session));

        // when / then
        mockMvc.perform(delete("/auth/sessions/{id}", session))
                .andExpect(status().isNotFound());
    }
}
