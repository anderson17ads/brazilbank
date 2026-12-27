package br.com.anderson17ads.brazilbank.application.usecase.auth.refresh;

import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.TokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidRefreshTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshAccessTokenServiceTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final String SECRET = "old-secret";
    private static final String HASH = "old-hash";

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private CredentialRepository credentialRepository;

    @Mock
    private TokenSecrets refreshTokenSecrets;

    @Mock
    private AccessTokenIssuer accessTokenIssuer;

    private boolean ranInsideUnitOfWork;
    private RefreshAccessTokenService useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        when(refreshTokenSecrets.hash(SECRET)).thenReturn(HASH);
        useCase = new RefreshAccessTokenService(
                refreshTokenRepository, credentialRepository, refreshTokenSecrets, accessTokenIssuer, unitOfWork
        );
    }

    @Test
    void shouldGiveANewAccessTokenAndTheNextRefreshTokenOfTheSession() {
        // given
        RefreshToken current = givenStored(RefreshToken.startSession(
                CUSTOMER_ID, HASH, LocalDateTime.now().minusHours(1), Duration.ofDays(7), null));
        when(refreshTokenSecrets.generate()).thenReturn("new-secret");
        when(refreshTokenSecrets.hash("new-secret")).thenReturn("new-hash");
        AccessToken accessToken = new AccessToken("a.b.c", Duration.ofMinutes(15));
        // of the same session: ending it refuses this access token too
        when(accessTokenIssuer.issue(CUSTOMER_ID, current.getFamilyId())).thenReturn(accessToken);

        // when
        AuthTokens tokens = useCase.execute(new RefreshAccessTokenCommand(SECRET));

        // then
        assertThat(ranInsideUnitOfWork).isTrue();
        assertThat(tokens.accessToken()).isSameAs(accessToken);
        assertThat(tokens.refreshToken()).isEqualTo("new-secret");
        assertThat(current.isUsed()).isTrue();
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0)).isSameAs(current);
        assertThat(saved.getAllValues().get(1).getTokenHash()).isEqualTo("new-hash");
        assertThat(saved.getAllValues().get(1).getFamilyId()).isEqualTo(current.getFamilyId());
    }

    @Test
    void shouldLockTheCredentialBeforeTheToken() {
        // given
        givenStored(RefreshToken.startSession(CUSTOMER_ID, HASH, LocalDateTime.now().minusHours(1), Duration.ofDays(7), null));
        when(refreshTokenSecrets.generate()).thenReturn("new-secret");
        when(refreshTokenSecrets.hash("new-secret")).thenReturn("new-hash");

        // when
        useCase.execute(new RefreshAccessTokenCommand(SECRET));

        // then: the same order as the logout and the password change, so they never wait for each other in a circle
        InOrder order = inOrder(credentialRepository, refreshTokenRepository);
        order.verify(credentialRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(refreshTokenRepository).lockByTokenHash(HASH);
    }

    @Test
    void shouldRefuseAnUnknownToken() {
        // given
        when(refreshTokenRepository.findCustomerIdByTokenHash(HASH)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new RefreshAccessTokenCommand(SECRET)))
                .isInstanceOf(InvalidRefreshTokenException.class);
        verifyNoInteractions(credentialRepository, accessTokenIssuer);
    }

    @Test
    void shouldRefuseAnExpiredToken() {
        // given
        givenStored(RefreshToken.startSession(CUSTOMER_ID, HASH, LocalDateTime.now().minusDays(8), Duration.ofDays(7), null));

        // when / then
        assertThatThrownBy(() -> useCase.execute(new RefreshAccessTokenCommand(SECRET)))
                .isInstanceOf(InvalidRefreshTokenException.class);
        verify(refreshTokenRepository, never()).save(any());
        verify(refreshTokenRepository, never()).revokeFamily(any(), any());
    }

    @Test
    void shouldRefuseARevokedTokenWithoutRevokingAgain() {
        // given
        LocalDateTime login = LocalDateTime.now().minusHours(1);
        givenStored(new RefreshToken(UUID.randomUUID(), CUSTOMER_ID, UUID.randomUUID(), HASH, login,
                login.plusDays(7), null, login.plusMinutes(5), null));

        // when / then
        assertThatThrownBy(() -> useCase.execute(new RefreshAccessTokenCommand(SECRET)))
                .isInstanceOf(InvalidRefreshTokenException.class);
        verify(refreshTokenRepository, never()).revokeFamily(any(), any());
    }

    @Test
    void shouldEndTheWholeSessionWhenAUsedTokenComesBack() {
        // given a token already exchanged for the next one
        LocalDateTime login = LocalDateTime.now().minusHours(1);
        RefreshToken used = givenStored(new RefreshToken(UUID.randomUUID(), CUSTOMER_ID, UUID.randomUUID(), HASH,
                login, login.plusDays(7), login.plusMinutes(15), null, null));

        // when / then
        assertThatThrownBy(() -> useCase.execute(new RefreshAccessTokenCommand(SECRET)))
                .isInstanceOf(InvalidRefreshTokenException.class);
        verify(refreshTokenRepository).revokeFamily(eq(used.getFamilyId()), any(LocalDateTime.class));
        verify(refreshTokenRepository, never()).save(any());
        verifyNoInteractions(accessTokenIssuer);
    }

    @Test
    void shouldRefuseATokenDeletedByTheCleanupMeanwhile() {
        // given
        when(refreshTokenRepository.findCustomerIdByTokenHash(HASH)).thenReturn(Optional.of(CUSTOMER_ID));
        when(refreshTokenRepository.lockByTokenHash(HASH)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(new RefreshAccessTokenCommand(SECRET)))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    private RefreshToken givenStored(RefreshToken token) {
        when(refreshTokenRepository.findCustomerIdByTokenHash(HASH)).thenReturn(Optional.of(token.getCustomerId()));
        when(refreshTokenRepository.lockByTokenHash(HASH)).thenReturn(Optional.of(token));
        return token;
    }
}
