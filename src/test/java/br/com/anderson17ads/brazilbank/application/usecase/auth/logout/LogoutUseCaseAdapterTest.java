package br.com.anderson17ads.brazilbank.application.usecase.auth.logout;

import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;
import br.com.anderson17ads.brazilbank.application.port.RefreshTokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogoutUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private CredentialRepository credentialRepository;

    @Mock
    private RefreshTokenSecrets refreshTokenSecrets;

    private boolean ranInsideUnitOfWork;
    private LogoutUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        when(refreshTokenSecrets.hash("secret")).thenReturn("hash");
        useCase = new LogoutUseCaseAdapter(refreshTokenRepository, credentialRepository, refreshTokenSecrets, unitOfWork);
    }

    @Test
    void shouldEndTheSessionOfTheToken() {
        // given
        RefreshToken token = RefreshToken.startSession(CUSTOMER_ID, "hash", LocalDateTime.now(), Duration.ofDays(7));
        when(refreshTokenRepository.findCustomerIdByTokenHash("hash")).thenReturn(Optional.of(CUSTOMER_ID));
        when(refreshTokenRepository.lockByTokenHash("hash")).thenReturn(Optional.of(token));

        // when
        useCase.execute(new LogoutCommand("secret"));

        // then
        assertThat(ranInsideUnitOfWork).isTrue();
        InOrder order = inOrder(credentialRepository, refreshTokenRepository);
        order.verify(credentialRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(refreshTokenRepository).revokeFamily(eq(token.getFamilyId()), any(LocalDateTime.class));
    }

    @Test
    void shouldDoNothingForAnUnknownToken() {
        // given
        when(refreshTokenRepository.findCustomerIdByTokenHash("hash")).thenReturn(Optional.empty());

        // when
        useCase.execute(new LogoutCommand("secret"));

        // then
        verifyNoInteractions(credentialRepository);
        verify(refreshTokenRepository, never()).revokeFamily(any(), any());
    }
}
