package br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions;

import br.com.anderson17ads.brazilbank.application.command.auth.ListSessionsCommand;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListSessionsServiceTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void shouldListTheSessionsOfTheLoggedInCustomer() {
        // given
        LocalDateTime login = LocalDateTime.now().minusHours(2);
        ActiveSession session = new ActiveSession(UUID.randomUUID(), login, login.plusHours(1), login.plusDays(7),
                "Mozilla/5.0 (iPhone)");
        PageResult<ActiveSession> page = new PageResult<>(List.of(session), 0, 20, 1);
        when(refreshTokenRepository.findActiveSessionsOf(eq(CUSTOMER_ID), any(LocalDateTime.class), eq(0), eq(20)))
                .thenReturn(page);

        // when
        PageResult<ActiveSession> result = new ListSessionsService(refreshTokenRepository)
                .execute(new ListSessionsCommand(CUSTOMER_ID, 0, 20));

        // then
        assertThat(result).isSameAs(page);
    }
}
