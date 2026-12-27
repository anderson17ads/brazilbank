package br.com.anderson17ads.brazilbank.application.usecase.auth.endSession;

import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.SessionNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EndSessionServiceTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID SESSION_ID = UUID.randomUUID();

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private CredentialRepository credentialRepository;

    private boolean ranInsideUnitOfWork;
    private EndSessionService useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        useCase = new EndSessionService(refreshTokenRepository, credentialRepository, unitOfWork);
    }

    @Test
    void shouldEndTheSessionAfterLockingTheCredentialOfItsCustomer() {
        // given
        when(refreshTokenRepository.isActiveSessionOf(eq(CUSTOMER_ID), eq(SESSION_ID), any(LocalDateTime.class)))
                .thenReturn(true);

        // when
        useCase.execute(new EndSessionCommand(CUSTOMER_ID, SESSION_ID));

        // then: a refresh of the session in progress finishes before the check, and its token is revoked too
        assertThat(ranInsideUnitOfWork).isTrue();
        InOrder order = inOrder(credentialRepository, refreshTokenRepository);
        order.verify(credentialRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(refreshTokenRepository).isActiveSessionOf(eq(CUSTOMER_ID), eq(SESSION_ID), any(LocalDateTime.class));
        order.verify(refreshTokenRepository).revokeFamily(eq(SESSION_ID), any(LocalDateTime.class));
    }

    @Test
    void shouldAnswerNotFoundWhenTheSessionIsOfSomeoneElseOrHasEnded() {
        // given
        when(refreshTokenRepository.isActiveSessionOf(eq(CUSTOMER_ID), eq(SESSION_ID), any(LocalDateTime.class)))
                .thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(new EndSessionCommand(CUSTOMER_ID, SESSION_ID)))
                .isInstanceOf(SessionNotFoundException.class)
                .hasMessage("Session " + SESSION_ID + " not found");
        verify(refreshTokenRepository, never()).revokeFamily(any(), any());
    }
}
