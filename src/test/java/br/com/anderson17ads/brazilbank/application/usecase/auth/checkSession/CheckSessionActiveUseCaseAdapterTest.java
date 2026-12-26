package br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession;

import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CheckSessionActiveUseCaseAdapterTest {

    private static final UUID SESSION_ID = UUID.randomUUID();

    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final CheckSessionActiveUseCaseAdapter useCase = new CheckSessionActiveUseCaseAdapter(refreshTokenRepository);

    @Test
    void shouldSayTheSessionIsActiveWhenItWasNotEnded() {
        // given
        when(refreshTokenRepository.isSessionRevoked(SESSION_ID)).thenReturn(false);

        // when / then
        assertThat(useCase.execute(SESSION_ID)).isTrue();
    }

    @Test
    void shouldSayTheSessionIsNotActiveWhenItWasEnded() {
        // given
        when(refreshTokenRepository.isSessionRevoked(SESSION_ID)).thenReturn(true);

        // when / then
        assertThat(useCase.execute(SESSION_ID)).isFalse();
    }
}
